package com.bprr.casemanagement.cases.api;

import java.time.Instant;

/**
 * Filters for case reports. Every field is optional.
 *
 * @param from     cases opened at or after (for trends: the start of the period)
 * @param to       cases opened before (for trends: the end of the period)
 * @param openOnly only cases that are not resolved or closed
 */
public record CaseReportFilter(Instant from, Instant to, CaseStatus status, CasePriority priority,
                               CaseSeverity severity, CaseType type, String category, String assignee, Long teamId,
                               Boolean openOnly) {

    public static CaseReportFilter none() {
        return new CaseReportFilter(null, null, null, null, null, null, null, null, null, null);
    }

    public CaseReportFilter onlyOpen() {
        return new CaseReportFilter(from, to, status, priority, severity, type, category, assignee, teamId, true);
    }
}
