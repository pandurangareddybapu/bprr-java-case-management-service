package com.bprr.casemanagement.cases.domain;

/** Whether a parent case may be resolved or closed while it has open child cases. */
public enum ParentCompletionRule {
    /** The parent can only be resolved or closed when every child case is resolved or closed. */
    ALL_CHILDREN_CLOSED,
    /** Children are processed independently; they never block the parent. */
    INDEPENDENT
}
