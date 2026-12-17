package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;

/** Optional filters for searching cases. A null field means "do not filter on this". */
public record CaseSearchCriteria(
        CaseStatus status,
        CasePriority priority,
        CaseSeverity severity,
        CaseType type,
        String category,
        Long teamId,
        String assignee,
        String text,
        Boolean overdue) {
}
