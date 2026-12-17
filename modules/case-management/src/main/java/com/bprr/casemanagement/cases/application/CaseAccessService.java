package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseAccessApi;
import com.bprr.casemanagement.cases.api.CaseActivity;
import com.bprr.casemanagement.cases.api.CaseActivityApi;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.transaction.annotation.Propagation;
import com.bprr.casemanagement.cases.api.CaseSummary;
import com.bprr.casemanagement.cases.domain.CaseRelationship;
import com.bprr.casemanagement.cases.infrastructure.CaseRelationshipRepository;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import com.bprr.casemanagement.shared.CaseId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Implementation of the module's public {@link CaseAccessApi} and {@link CaseActivityApi}. */
@Service
@Transactional(readOnly = true)
class CaseAccessService implements CaseAccessApi, CaseActivityApi {

    private final CaseRepository cases;
    private final CaseRelationshipRepository relationships;
    private final CaseHistoryService history;

    CaseAccessService(CaseRepository cases, CaseRelationshipRepository relationships, CaseHistoryService history) {
        this.cases = cases;
        this.relationships = relationships;
        this.history = history;
    }

    /** Every authenticated role may currently see every case; team-level rules come with step 6. */
    @Override
    public boolean canView(CaseId caseId, String username) {
        return username != null && exists(caseId);
    }

    @Override
    public boolean canModify(CaseId caseId, String username) {
        return username != null && cases.findById(caseId.value())
                .map(c -> c.getStatus() != CaseStatus.CLOSED).orElse(false);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(CaseId caseId, CaseActivity activity, String oldValue, String newValue) {
        var caseFile = cases.findById(caseId.value())
                .orElseThrow(() -> new ResourceNotFoundException("Case", caseId.value()));
        history.record(caseFile, CaseEventType.valueOf(activity.name()), oldValue, newValue, null);
    }

    @Override
    public boolean exists(CaseId caseId) {
        return cases.existsById(caseId.value());
    }

    @Override
    public Optional<CaseSummary> find(CaseId caseId) {
        return cases.findById(caseId.value()).map(c -> new CaseSummary(CaseId.of(c.getId()), c.getCaseNumber(),
                c.getTitle(), c.getType(), c.getStatus(), c.getPriority(), c.getSeverity(), c.getCategoryCode(),
                c.getAssignee(), c.getTeamId(),
                relationships.findByChildCaseId(c.getId()).map(CaseRelationship::getParentCaseId).map(CaseId::of)
                        .orElse(null)));
    }
}
