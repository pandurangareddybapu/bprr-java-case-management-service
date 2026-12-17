package com.bprr.casemanagement.domain;

/** The kinds of change recorded in a case's history. */
public enum CaseEventType {
    CREATED,
    UPDATED,
    STATUS_CHANGED,
    ASSIGNED,
    NOTE_ADDED,
    ESCALATED,
    TASK_ADDED,
    TASK_UPDATED,
    PARTY_ADDED,
    PARTY_REMOVED,
    DOCUMENT_ADDED,
    DOCUMENT_REMOVED
}
