package com.bprr.casemanagement.sla.domain;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkingCalendarTest {

    private static final ZoneId LONDON = ZoneId.of("Europe/London");

    private static WorkingCalendar officeHours(ZoneId zone, Set<LocalDate> holidays) {
        Map<DayOfWeek, WorkingCalendar.Window> hours = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : new DayOfWeek[]{DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY}) {
            hours.put(day, new WorkingCalendar.Window(LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        return new WorkingCalendar(zone, false, hours, holidays);
    }

    private static Instant at(String localDateTime, ZoneId zone) {
        return LocalDateTime.parse(localDateTime).atZone(zone).toInstant();
    }

    @Test
    void eightWorkingHoursFromFridayAfternoonEndOnMonday() {
        var calendar = officeHours(LONDON, Set.of());
        // 2026-12-11 is a Friday
        assertThat(calendar.add(at("2026-12-11T16:00", LONDON), Duration.ofHours(8)))
                .isEqualTo(at("2026-12-14T16:00", LONDON)); // 1 hour on Friday, 7 on Monday
    }

    @Test
    void timeOutsideWorkingHoursStartsAtTheNextOpening() {
        var calendar = officeHours(LONDON, Set.of());
        assertThat(calendar.add(at("2026-12-12T10:00", LONDON), Duration.ofHours(1))) // Saturday
                .isEqualTo(at("2026-12-14T10:00", LONDON));
        assertThat(calendar.add(at("2026-12-14T07:30", LONDON), Duration.ofMinutes(30))) // before opening
                .isEqualTo(at("2026-12-14T09:30", LONDON));
        assertThat(calendar.add(at("2026-12-14T17:00", LONDON), Duration.ofMinutes(1))) // exactly at closing
                .isEqualTo(at("2026-12-15T09:01", LONDON));
    }

    @Test
    void holidaysAreSkipped() {
        var calendar = officeHours(LONDON, Set.of(LocalDate.parse("2026-12-25"), LocalDate.parse("2026-12-28")));
        // Thu 24th 16:00 + 2h: 1h on the 24th, Fri 25th and Mon 28th are holidays, so Tue 29th 10:00
        assertThat(calendar.add(at("2026-12-24T16:00", LONDON), Duration.ofHours(2)))
                .isEqualTo(at("2026-12-29T10:00", LONDON));
    }

    @Test
    void betweenCountsOnlyWorkingTime() {
        var calendar = officeHours(LONDON, Set.of());
        assertThat(calendar.between(at("2026-12-11T16:00", LONDON), at("2026-12-14T16:00", LONDON)))
                .isEqualTo(Duration.ofHours(8));
        assertThat(calendar.between(at("2026-12-12T00:00", LONDON), at("2026-12-13T23:59", LONDON)))
                .isZero(); // a weekend
        assertThat(calendar.between(at("2026-12-14T15:00", LONDON), at("2026-12-11T16:00", LONDON)))
                .isZero(); // backwards
    }

    @Test
    void addAndBetweenAreInverse() {
        var calendar = officeHours(LONDON, Set.of(LocalDate.parse("2026-12-25")));
        Instant start = at("2026-12-20T13:17", LONDON);
        for (long minutes : new long[]{1, 59, 480, 481, 2400, 9000}) {
            Instant end = calendar.add(start, Duration.ofMinutes(minutes));
            assertThat(calendar.between(start, end)).as("%d minutes", minutes).isEqualTo(Duration.ofMinutes(minutes));
        }
    }

    @Test
    void workingHoursFollowTheLocalClockAcrossDaylightSavingChanges() {
        var calendar = officeHours(LONDON, Set.of());
        // Clocks go forward on Sunday 2026-03-29; Monday's 09:00 local is 08:00 UTC
        Instant fridayEvening = at("2026-03-27T17:00", LONDON);
        assertThat(calendar.add(fridayEvening, Duration.ofMinutes(1)))
                .isEqualTo(Instant.parse("2026-03-30T08:01:00Z"));
    }

    @Test
    void aWindowEndingAtMidnightRunsToTheEndOfTheDay() {
        var calendar = new WorkingCalendar(ZoneId.of("UTC"), false,
                Map.of(DayOfWeek.MONDAY, new WorkingCalendar.Window(LocalTime.of(20, 0), LocalTime.MIDNIGHT)), Set.of());
        assertThat(calendar.add(Instant.parse("2026-12-14T20:00:00Z"), Duration.ofHours(4)))
                .isEqualTo(Instant.parse("2026-12-15T00:00:00Z"));
    }

    @Test
    void twentyFourSevenCountsPlainTime() {
        Instant start = Instant.parse("2026-12-12T10:00:00Z");
        assertThat(WorkingCalendar.TWENTY_FOUR_SEVEN.add(start, Duration.ofDays(3)))
                .isEqualTo(Instant.parse("2026-12-15T10:00:00Z"));
        assertThat(WorkingCalendar.TWENTY_FOUR_SEVEN.between(start, Instant.parse("2026-12-15T10:00:00Z")))
                .isEqualTo(Duration.ofDays(3));
    }

    @Test
    void refusesCalendarsWithoutWorkingTime() {
        assertThatThrownBy(() -> new WorkingCalendar(LONDON, false, Map.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WorkingCalendar.Window(LocalTime.of(17, 0), LocalTime.of(9, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
