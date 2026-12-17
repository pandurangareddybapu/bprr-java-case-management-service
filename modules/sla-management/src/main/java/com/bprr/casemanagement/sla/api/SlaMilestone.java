package com.bprr.casemanagement.sla.api;

/** What a case status change means for the SLA clocks. */
public enum SlaMilestone {
    /** Nothing beyond a possible pause or resume. */
    NONE,
    /** Someone started working the case: the response SLA is met. */
    RESPONDED,
    /** The case is resolved or closed: both SLAs stop. */
    COMPLETED,
    /** The case was reopened: the resolution SLA starts again. */
    REOPENED
}
