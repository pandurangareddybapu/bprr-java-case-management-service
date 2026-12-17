package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.CasePriority;
import com.bprr.casemanagement.domain.CaseStatus;
import com.bprr.casemanagement.domain.CaseType;

/** Optional filters for searching cases. A null field means "do not filter on this". */
public record CaseSearchCriteria(
        CaseStatus status,
        CasePriority priority,
        CaseType type,
        String assignee,
        String text,
        Boolean overdue) {
}
