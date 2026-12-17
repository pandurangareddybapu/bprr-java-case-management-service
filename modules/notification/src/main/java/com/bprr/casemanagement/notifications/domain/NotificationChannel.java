package com.bprr.casemanagement.notifications.domain;

public enum NotificationChannel {
    /** Stored in {@code notifications} and shown in the application. */
    IN_APP,
    /** Sent by email (HTML), with delivery tracking and retries. */
    EMAIL
}
