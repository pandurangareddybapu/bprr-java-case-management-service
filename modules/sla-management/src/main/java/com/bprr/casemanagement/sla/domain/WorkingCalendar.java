package com.bprr.casemanagement.sla.domain;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Working-time arithmetic for one business calendar: working hours per weekday in a time zone,
 * minus holidays. Immutable and free of persistence, so it is easy to test.
 * <p>
 * Example: with Monday–Friday 09:00–17:00, adding 8 working hours to Friday 16:00 gives Monday 16:00.
 * A window ending at 00:00 runs to midnight. A 24×7 calendar counts plain elapsed time.
 */
public final class WorkingCalendar {

    /** A calendar is refused when it has no working time in this many days. */
    static final int MAX_DAYS = 3660;

    public static final WorkingCalendar TWENTY_FOUR_SEVEN = new WorkingCalendar(ZoneId.of("UTC"), true, Map.of(), Set.of());

    public record Window(LocalTime start, LocalTime end) {
        public Window {
            if (!end.equals(LocalTime.MIDNIGHT) && !end.isAfter(start)) {
                throw new IllegalArgumentException("Working hours must end after they start: " + start + "-" + end);
            }
        }
    }

    private final ZoneId zone;
    private final boolean twentyFourSeven;
    private final Map<DayOfWeek, Window> hours;
    private final Set<LocalDate> holidays;

    public WorkingCalendar(ZoneId zone, boolean twentyFourSeven, Map<DayOfWeek, Window> hours, Set<LocalDate> holidays) {
        this.zone = zone;
        this.twentyFourSeven = twentyFourSeven;
        this.hours = hours.isEmpty() ? Map.of() : new EnumMap<>(hours);
        this.holidays = Set.copyOf(holidays);
        if (!twentyFourSeven && this.hours.isEmpty()) {
            throw new IllegalArgumentException("A calendar needs working hours on at least one day, or 24x7.");
        }
    }

    /** The instant reached after {@code amount} of working time, starting at {@code start}. */
    public Instant add(Instant start, Duration amount) {
        if (amount.isNegative() || amount.isZero()) {
            return start;
        }
        if (twentyFourSeven) {
            return start.plus(amount);
        }
        Duration remaining = amount;
        Instant cursor = start;
        LocalDate date = start.atZone(zone).toLocalDate();
        for (int i = 0; i < MAX_DAYS; i++, date = date.plusDays(1)) {
            var window = windowOn(date);
            if (window.isPresent()) {
                Instant open = window.get()[0];
                Instant close = window.get()[1];
                Instant begin = cursor.isAfter(open) ? cursor : open;
                if (begin.isBefore(close)) {
                    Duration available = Duration.between(begin, close);
                    if (remaining.compareTo(available) <= 0) {
                        return begin.plus(remaining);
                    }
                    remaining = remaining.minus(available);
                }
            }
        }
        throw new IllegalStateException("The calendar has no working time in the next " + MAX_DAYS + " days.");
    }

    /** Working time between two instants; zero when {@code to} is not after {@code from}. */
    public Duration between(Instant from, Instant to) {
        if (!to.isAfter(from)) {
            return Duration.ZERO;
        }
        if (twentyFourSeven) {
            return Duration.between(from, to);
        }
        Duration total = Duration.ZERO;
        LocalDate last = to.atZone(zone).toLocalDate();
        for (LocalDate date = from.atZone(zone).toLocalDate(); !date.isAfter(last); date = date.plusDays(1)) {
            var window = windowOn(date);
            if (window.isPresent()) {
                Instant begin = later(from, window.get()[0]);
                Instant end = earlier(to, window.get()[1]);
                if (begin.isBefore(end)) {
                    total = total.plus(Duration.between(begin, end));
                }
            }
        }
        return total;
    }

    public boolean isTwentyFourSeven() {
        return twentyFourSeven;
    }

    public ZoneId zone() {
        return zone;
    }

    private Optional<Instant[]> windowOn(LocalDate date) {
        if (holidays.contains(date)) {
            return Optional.empty();
        }
        Window window = hours.get(date.getDayOfWeek());
        if (window == null) {
            return Optional.empty();
        }
        ZonedDateTime open = date.atTime(window.start()).atZone(zone);
        ZonedDateTime close = window.end().equals(LocalTime.MIDNIGHT)
                ? date.plusDays(1).atStartOfDay(zone)
                : date.atTime(window.end()).atZone(zone);
        return Optional.of(new Instant[]{open.toInstant(), close.toInstant()});
    }

    private static Instant later(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private static Instant earlier(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
