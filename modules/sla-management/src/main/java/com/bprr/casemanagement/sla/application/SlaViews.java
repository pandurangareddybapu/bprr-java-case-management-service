package com.bprr.casemanagement.sla.application;

import com.bprr.casemanagement.sla.api.SlaKind;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Response bodies of the SLA API. */
public final class SlaViews {

    private SlaViews() {
    }

    public record PolicyView(Long id, String name, String caseType, String priority, String category,
                             String severity, Integer responseMinutes, int resolutionMinutes,
                             Set<String> pauseStatuses, Long calendarId, String calendarName, boolean active,
                             List<LevelView> levels) {
    }

    public record LevelView(SlaKind kind, int level, int thresholdPercent, List<String> notifyUsers,
                            boolean escalateCase) {
    }

    public record CalendarView(Long id, String name, String timeZone, boolean twentyFourSeven, boolean active,
                               Map<DayOfWeek, HoursView> hours, List<HolidayView> holidays) {
    }

    public record HoursView(LocalTime start, LocalTime end) {
    }

    public record HolidayView(LocalDate date, String name) {
    }

    public record BreachView(Long id, Long caseId, String caseNumber, SlaKind kind, Instant deadline,
                             Instant detectedAt) {
    }

    public record EscalationView(Long id, Long caseId, String caseNumber, SlaKind kind, int level,
                                 int thresholdPercent, Instant escalatedAt, String eventId) {
    }

    public record MonitoringRunView(Long id, Instant startedAt, Instant finishedAt, String status, int checked,
                                    int levelsRaised, int breaches, int failures, String error) {
    }

    public record UpcomingDeadlineView(Long caseId, String caseNumber, SlaKind kind, Instant deadline,
                                       int escalationLevel) {
    }

    /**
     * @param compliancePercent share of clocks met in the period that were met on time; null when none were met
     */
    public record KindSummary(SlaKind kind, long running, long paused, long approaching, long breachedOpen,
                              long metInPeriod, long metOnTimeInPeriod, Double compliancePercent) {
    }

    public record Dashboard(Instant since, List<KindSummary> kinds, long breachesInPeriod,
                            List<UpcomingDeadlineView> dueWithin24Hours, MonitoringRunView lastRun) {
    }
}
