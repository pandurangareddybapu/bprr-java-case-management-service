package com.bprr.casemanagement.domain;

/** The kind of case. New types can later move to a reference table if they need to be configurable. */
public enum CaseType {
    COMPLAINT,
    CLAIM,
    INVESTIGATION,
    SERVICE_REQUEST
}
