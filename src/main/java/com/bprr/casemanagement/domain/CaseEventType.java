package com.bprr.casemanagement.domain;

/** The kinds of change recorded in a case's history. */
public enum CaseEventType {
    CREATED,
    UPDATED,
    STATUS_CHANGED,
    ASSIGNED,
    NOTE_ADDED
}
