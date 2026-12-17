package com.bprr.casemanagement.sla.api;

import com.bprr.casemanagement.shared.CaseId;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * Synchronous API of the SLA module. Called by Case Management inside its own transaction,
 * so the case change and the SLA change commit together.
 */
public interface SlaApi {

    /**
     * Picks the matching policy and starts the response and resolution clocks. Idempotent.
     *
     * @return empty when no active policy matches: the case then has no SLA
     */
    Optional<CaseSlaStatus> startTracking(CaseSlaRequest request);

    /**
     * The case's type, priority, severity or category changed: picks the policy again and
     * recomputes the open clocks from their original start.
     */
    Optional<CaseSlaStatus> reclassify(CaseSlaRequest request);

    /**
     * The case moved to {@code status}. Pauses or resumes the open clocks according to the policy's
     * pausing statuses, and applies the milestone (responded, completed, reopened).
     */
    Optional<CaseSlaStatus> statusChanged(CaseId caseId, String status, SlaMilestone milestone);

    Optional<CaseSlaStatus> status(CaseId caseId);

    /** Batch variant for lists of cases. Cases without tracking are left out. */
    Map<CaseId, CaseSlaStatus> statuses(Collection<CaseId> caseIds);
}
