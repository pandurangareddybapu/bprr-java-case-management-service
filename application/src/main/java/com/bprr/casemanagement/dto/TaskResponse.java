package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.TaskStatus;

import java.time.Instant;

public record TaskResponse(
        Long id,
        Long caseId,
        String caseNumber,
        String title,
        String description,
        TaskStatus status,
        String assignee,
        Instant dueAt,
        boolean overdue,
        Instant completedAt,
        Instant createdAt,
        String createdBy) {
}
