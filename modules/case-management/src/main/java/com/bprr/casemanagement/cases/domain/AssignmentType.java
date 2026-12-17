package com.bprr.casemanagement.cases.domain;

public enum AssignmentType {
    /** Chosen by a person. */
    MANUAL,
    /** Chosen by routing rules. */
    AUTOMATIC,
    /** Moved from one assignee to another. */
    REASSIGNMENT
}
