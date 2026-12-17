package com.bprr.casemanagement.notifications.domain;

/** What a notification is about. Each type has a trigger (who hears about it) and templates. */
public enum NotificationType {
    CASE_CREATED,
    CASE_ASSIGNED,
    CASE_REASSIGNED,
    STATUS_CHANGED,
    CASE_ESCALATED,
    CASE_RESOLVED,
    CASE_CLOSED,
    TASK_ASSIGNED,
    SLA_APPROACHING,
    SLA_BREACHED,
    DOCUMENT_UPLOADED
}
