package com.bprr.casemanagement.cases.api;

import java.time.LocalDate;

/** Result shapes of {@link CaseReportingApi}. */
public final class CaseReports {

    private CaseReports() {
    }

    /**
     * @param resolvedWithinDuePercent share of resolved cases resolved by their due date; null when none
     * @param averageResolutionHours   mean time from opening to resolution; null when none
     */
    public record Overview(long totalCases, long openCases, long unassignedOpenCases, long overdueOpenCases,
                           long escalatedOpenCases, long resolvedCases, Double resolvedWithinDuePercent,
                           Double averageResolutionHours) {
    }

    /** Cases opened, resolved and closed on one day (UTC). */
    public record DailyCounts(LocalDate day, long opened, long resolved, long closed) {
    }

    public record UserWorkload(String assignee, long openCases, long overdueCases, long escalatedCases,
                               long openTasks) {
    }

    public record TeamWorkload(Long teamId, String teamName, long openCases, long unassignedOpenCases,
                               long overdueCases, long escalatedCases) {
    }
}
