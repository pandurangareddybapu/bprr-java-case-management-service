package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.CaseEventType;

import java.time.Instant;

public record HistoryResponse(
        Long id,
        CaseEventType eventType,
        String oldValue,
        String newValue,
        String comment,
        Instant createdAt,
        String createdBy) {
}
