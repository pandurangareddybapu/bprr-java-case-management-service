package com.bprr.casemanagement.cases.api;

import java.util.List;
import java.util.Map;

/**
 * Aggregate figures about cases, for the administration module. The queries run in the database,
 * inside the module that owns the tables. Maps contain every constant (0 when there are none).
 */
public interface CaseReportingApi {

    CaseReports.Overview overview(CaseReportFilter filter);

    Map<CaseStatus, Long> countByStatus(CaseReportFilter filter);

    Map<CasePriority, Long> countByPriority(CaseReportFilter filter);

    Map<CaseSeverity, Long> countBySeverity(CaseReportFilter filter);

    Map<CaseType, Long> countByType(CaseReportFilter filter);

    /** Keyed by category code; cases without a category under {@code "NONE"}. */
    Map<String, Long> countByCategory(CaseReportFilter filter);

    /**
     * Per day in the filter's period (required): cases opened, resolved and closed. Days without any are
     * left out. The other filters apply to the cases counted.
     */
    List<CaseReports.DailyCounts> dailyCounts(CaseReportFilter filter);

    /** Open cases, overdue and escalated ones, and open tasks per assignee; busiest first. */
    List<CaseReports.UserWorkload> workloadByUser(CaseReportFilter filter);

    /** Open, unassigned, overdue and escalated cases per team; cases without a team are left out. */
    List<CaseReports.TeamWorkload> workloadByTeam(CaseReportFilter filter);
}
