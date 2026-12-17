package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.sla.api.CaseSlaRequest;
import com.bprr.casemanagement.sla.api.CaseSlaStatus;
import com.bprr.casemanagement.sla.api.SlaApi;
import com.bprr.casemanagement.sla.api.SlaMilestone;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * The case module's only caller of {@link SlaApi}. Keeps {@code cases.due_at}, a copy of the resolution
 * deadline used by search and reports, in step with the SLA module (empty while the clock is paused).
 */
@Component
class CaseSlaSynchronizer {

    private final SlaApi sla;

    CaseSlaSynchronizer(SlaApi sla) {
        this.sla = sla;
    }

    void start(CaseFile caseFile) {
        apply(caseFile, sla.startTracking(request(caseFile)));
    }

    void reclassify(CaseFile caseFile) {
        apply(caseFile, sla.reclassify(request(caseFile)));
    }

    void statusChanged(CaseFile caseFile, CaseStatus to) {
        apply(caseFile, sla.statusChanged(CaseId.of(caseFile.getId()), to.name(), milestone(to)));
    }

    /** What a status means for the SLA clocks. */
    static SlaMilestone milestone(CaseStatus status) {
        return switch (status) {
            case IN_PROGRESS, PENDING -> SlaMilestone.RESPONDED;
            case RESOLVED, CLOSED -> SlaMilestone.COMPLETED;
            case REOPENED -> SlaMilestone.REOPENED;
            case NEW, ASSIGNED, ESCALATED -> SlaMilestone.NONE;
        };
    }

    private static void apply(CaseFile caseFile, Optional<CaseSlaStatus> status) {
        caseFile.setDueAt(status.map(CaseSlaStatus::activeResolutionDeadline).orElse(null));
    }

    private static CaseSlaRequest request(CaseFile c) {
        return new CaseSlaRequest(CaseId.of(c.getId()), c.getCaseNumber(), c.getType().name(), c.getPriority().name(),
                c.getSeverity().name(), c.getCategoryCode(), c.getCreatedAt());
    }
}
