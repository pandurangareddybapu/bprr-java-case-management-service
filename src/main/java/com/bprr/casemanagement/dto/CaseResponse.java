package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.CasePriority;
import com.bprr.casemanagement.domain.CaseStatus;
import com.bprr.casemanagement.domain.CaseType;

import java.time.Instant;
import java.util.Set;

public record CaseResponse(
        Long id,
        String caseNumber,
        String title,
        String description,
        CaseType type,
        CaseStatus status,
        Set<CaseStatus> allowedNextStatuses,
        CasePriority priority,
        String assignee,
        Instant dueAt,
        boolean overdue,
        Instant resolvedAt,
        Instant closedAt,
        Instant escalatedAt,
        Instant createdAt,
        String createdBy,
        Instant updatedAt,
        String updatedBy,
        long version) {
}
