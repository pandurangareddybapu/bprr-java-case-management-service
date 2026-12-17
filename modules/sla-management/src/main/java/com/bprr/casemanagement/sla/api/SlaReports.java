package com.bprr.casemanagement.sla.api;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.time.LocalDate;

/** Result shapes of {@link SlaReportingApi}. */
public final class SlaReports {

    private SlaReports() {
    }

    /**
     * Figures for one SLA kind.
     *
     * @param met                clocks met in the period
     * @param metOnTime          of those, met by their deadline
     * @param compliancePercent  metOnTime / met; null when none were met
     * @param averageHoursToMeet mean time from start to met, minus time paused; null when none were met
     * @param breachesInPeriod   deadlines missed (detected) in the period
     * @param running            open clocks counting down and not yet past their deadline
     * @param paused             open clocks paused now
     * @param breachedOpen       open clocks past their deadline now
     * @param approaching        open clocks that reached a warning level now
     */
    public record KindSummary(SlaKind kind, long met, long metOnTime, Double compliancePercent,
                              Double averageHoursToMeet, long breachesInPeriod, long running, long paused,
                              long breachedOpen, long approaching) {
    }

    /** Deadlines missed on one day (UTC). */
    public record DailyBreaches(LocalDate day, SlaKind kind, long breaches) {
    }

    public record UpcomingDeadline(CaseId caseId, String caseNumber, SlaKind kind, Instant deadline,
                                   int escalationLevel) {
    }
}
