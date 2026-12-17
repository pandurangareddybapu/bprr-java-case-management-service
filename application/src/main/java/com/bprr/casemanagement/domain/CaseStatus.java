package com.bprr.casemanagement.domain;

/** Lifecycle states of a case. The allowed transitions live in {@link com.bprr.casemanagement.workflow.CaseWorkflow}. */
public enum CaseStatus {
    NEW,
    ASSIGNED,
    IN_PROGRESS,
    PENDING_INFO,
    RESOLVED,
    CLOSED,
    REOPENED;

    public boolean isOpen() {
        return this != RESOLVED && this != CLOSED;
    }
}
