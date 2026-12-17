package com.bprr.casemanagement.admin.application;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** The response shapes of the original {@code /reports} endpoints, kept unchanged for existing clients. */
public final class LegacyReports {

    private LegacyReports() {
    }

    /**
     * @param resolvedWithinSlaPercent share of resolved cases resolved by their due date (null if none resolved)
     * @param averageResolutionHours   mean time from opening to resolution (null if none resolved)
     */
    public record Summary(Instant generatedAt, long totalCases, long openCases, long unassignedOpenCases,
                          long overdueOpenCases, long escalatedOpenCases, Map<CaseStatus, Long> byStatus,
                          Map<CasePriority, Long> openByPriority, Map<CaseType, Long> byType, long resolvedCases,
                          Double resolvedWithinSlaPercent, Double averageResolutionHours) {
    }

    public record AssigneeWorkload(String assignee, long openCases, long overdueCases, long openTasks) {
    }

    public record Workload(Instant generatedAt, long unassignedOpenCases, List<AssigneeWorkload> assignees) {
    }
}
