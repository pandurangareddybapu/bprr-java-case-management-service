package com.bprr.casemanagement.sla.api;

/** The two SLAs tracked for each case. */
public enum SlaKind {
    /** Time until someone starts working the case. */
    RESPONSE,
    /** Time until the case is resolved. */
    RESOLUTION
}
