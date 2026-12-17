package com.bprr.casemanagement.sla.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Working hours per weekday, a time zone and holidays. SLA time is counted only inside them. */
@Entity
@Table(name = "business_calendars")
public class BusinessCalendar extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "time_zone", nullable = false, length = 50)
    private String timeZone;

    @Column(name = "twenty_four_seven", nullable = false)
    private boolean twentyFourSeven;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "calendar", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("dayOfWeek")
    private List<BusinessHours> hours = new ArrayList<>();

    @OneToMany(mappedBy = "calendar", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("holidayDate")
    private List<BusinessHoliday> holidays = new ArrayList<>();

    @Version
    private long version;

    protected BusinessCalendar() {
    }

    public BusinessCalendar(String name, String timeZone, boolean twentyFourSeven) {
        this.name = name;
        this.timeZone = timeZone;
        this.twentyFourSeven = twentyFourSeven;
    }

    /** Replaces the working hours; validates them by building the calendar. */
    public void replaceHours(Map<DayOfWeek, WorkingCalendar.Window> newHours) {
        hours.clear();
        newHours.forEach((day, w) -> hours.add(new BusinessHours(this, day, w.start(), w.end())));
        toWorkingCalendar();
    }

    public void replaceHolidays(Map<LocalDate, String> newHolidays) {
        holidays.clear();
        newHolidays.forEach((date, label) -> holidays.add(new BusinessHoliday(this, date, label)));
    }

    public WorkingCalendar toWorkingCalendar() {
        Map<DayOfWeek, WorkingCalendar.Window> windows = new EnumMap<>(DayOfWeek.class);
        hours.forEach(h -> windows.put(h.getDayOfWeek(), new WorkingCalendar.Window(h.getStartTime(), h.getEndTime())));
        return new WorkingCalendar(ZoneId.of(timeZone), twentyFourSeven, windows,
                holidays.stream().map(BusinessHoliday::getHolidayDate).collect(Collectors.toSet()));
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public boolean isTwentyFourSeven() {
        return twentyFourSeven;
    }

    public void setTwentyFourSeven(boolean twentyFourSeven) {
        this.twentyFourSeven = twentyFourSeven;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<BusinessHours> getHours() {
        return List.copyOf(hours);
    }

    public List<BusinessHoliday> getHolidays() {
        return List.copyOf(holidays);
    }

    /** For views: start and end per weekday. */
    public Map<DayOfWeek, LocalTime[]> hoursByDay() {
        Map<DayOfWeek, LocalTime[]> map = new EnumMap<>(DayOfWeek.class);
        hours.forEach(h -> map.put(h.getDayOfWeek(), new LocalTime[]{h.getStartTime(), h.getEndTime()}));
        return map;
    }
}
