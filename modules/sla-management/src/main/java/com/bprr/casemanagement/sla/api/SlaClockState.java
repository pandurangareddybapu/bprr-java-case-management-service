package com.bprr.casemanagement.sla.api;

public enum SlaClockState {
    /** Counting down. */
    RUNNING,
    /** Stopped while the case is in a pausing status (e.g. waiting for the customer). */
    PAUSED,
    /** Past the deadline and not met yet. */
    BREACHED,
    /** Met before the deadline. */
    MET,
    /** Met, but after the deadline. */
    MISSED
}
