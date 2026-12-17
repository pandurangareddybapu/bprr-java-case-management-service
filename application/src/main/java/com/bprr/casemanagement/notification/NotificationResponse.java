package com.bprr.casemanagement.notification;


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
