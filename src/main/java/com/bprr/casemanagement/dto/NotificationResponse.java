package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.NotificationType;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        NotificationType type,
        Long caseId,
        String caseNumber,
        String message,
        boolean read,
        Instant createdAt) {
}
