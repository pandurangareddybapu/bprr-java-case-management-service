package com.bprr.casemanagement.cases.domain;

/** The kinds of change recorded in a case's history. */
public enum CaseEventType {
    CREATED,
    UPDATED,
    STATUS_CHANGED,
    ASSIGNED,
    REASSIGNED,
    PARENT_CHANGED,
    CHILD_ADDED,
    CHILD_REMOVED,
    NOTE_ADDED,
    ESCALATED,
    TASK_ADDED,
    TASK_UPDATED,
    PARTY_ADDED,
    PARTY_REMOVED,
    DOCUMENT_ADDED,
    DOCUMENT_REMOVED,
    DOCUMENT_ARCHIVED,
    TEAM_CHANGED
}
