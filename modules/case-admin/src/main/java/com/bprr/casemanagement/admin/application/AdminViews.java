package com.bprr.casemanagement.admin.application;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseReports;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.sla.api.SlaReports;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Response shapes of the administration API. */
public final class AdminViews {

    private AdminViews() {
    }

    public record Dashboard(Instant generatedAt, CaseReports.Overview cases, Map<CaseStatus, Long> byStatus,
                            Map<CasePriority, Long> openByPriority, List<SlaReports.KindSummary> sla,
                            List<SlaReports.UpcomingDeadline> dueWithin24Hours,
                            List<CaseReports.UserWorkload> busiestUsers, List<CaseReports.TeamWorkload> teams) {
    }

    public record StatusSummary(Instant generatedAt, long total, Map<CaseStatus, Long> byStatus) {
    }

    /**
     * @param byPriority all matching cases; {@code openByPriority} only open ones
     */
    public record PrioritySummary(Instant generatedAt, Map<CasePriority, Long> byPriority,
                                  Map<CasePriority, Long> openByPriority, Map<CaseSeverity, Long> bySeverity) {
    }

    public record BreakdownSummary(Instant generatedAt, Map<CaseType, Long> byType, Map<String, Long> byCategory) {
    }

    public record SlaSummary(Instant generatedAt, Instant from, Instant to, List<SlaReports.KindSummary> kinds,
                             List<SlaReports.UpcomingDeadline> dueWithin24Hours) {
    }

    public record UserWorkloads(Instant generatedAt, long unassignedOpenCases, List<CaseReports.UserWorkload> users) {
    }

    public record TeamWorkloads(Instant generatedAt, List<CaseReports.TeamWorkload> teams) {
    }

    public record CaseTrendPoint(LocalDate periodStart, long opened, long resolved, long closed) {
    }

    public record CaseTrend(TrendInterval interval, Instant from, Instant to, List<CaseTrendPoint> points,
                            long opened, long resolved, long closed) {
    }

    public record SlaBreachPoint(LocalDate periodStart, long response, long resolution, long total) {
    }

    public record SlaBreachTrend(TrendInterval interval, Instant from, Instant to, List<SlaBreachPoint> points,
                                 long total) {
    }
}
