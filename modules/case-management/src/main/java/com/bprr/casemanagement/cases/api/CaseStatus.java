package com.bprr.casemanagement.cases.api;

import com.fasterxml.jackson.annotation.JsonAlias;

/** Lifecycle states of a case. Allowed transitions are defined by the Case Management module. */
public enum CaseStatus {
    NEW,
    ASSIGNED,
    IN_PROGRESS,
    /** Waiting for information from someone outside the case team. Formerly PENDING_INFO. */
    @JsonAlias("PENDING_INFO")
    PENDING,
    ESCALATED,
    RESOLVED,
    CLOSED,
    REOPENED;

    public boolean isOpen() {
        return this != RESOLVED && this != CLOSED;
    }
}
