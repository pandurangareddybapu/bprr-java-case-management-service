package com.bprr.casemanagement.cases.api;

import com.bprr.casemanagement.shared.CaseId;

/** The facts about a case that other modules may need. */
public record CaseSummary(
        CaseId id,
        String caseNumber,
        String title,
        CaseType type,
        CaseStatus status,
        CasePriority priority,
        CaseSeverity severity,
        String category,
        String assignee,
        Long teamId,
        CaseId parentCaseId) {

    public boolean isOpen() {
        return status.isOpen();
    }
}
