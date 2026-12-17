package com.bprr.casemanagement.sla.api;

import com.bprr.casemanagement.shared.CaseId;

/**
 * The SLA picture of one case.
 *
 * @param response   null when the policy has no response target
 * @param resolution the resolution clock
 */
public record CaseSlaStatus(
        CaseId caseId,
        Long policyId,
        String policyName,
        String calendarName,
        SlaClock response,
        SlaClock resolution) {

    /** The resolution deadline while the clock is running; null while paused. */
    public java.time.Instant activeResolutionDeadline() {
        return resolution.state() == SlaClockState.PAUSED ? null : resolution.deadline();
    }
}
