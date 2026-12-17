package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseAccessApi;
import com.bprr.casemanagement.cases.api.CaseSummary;
import com.bprr.casemanagement.cases.domain.CaseRelationship;
import com.bprr.casemanagement.cases.infrastructure.CaseRelationshipRepository;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import com.bprr.casemanagement.shared.CaseId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Implementation of the module's public {@link CaseAccessApi}. */
@Service
@Transactional(readOnly = true)
class CaseAccessService implements CaseAccessApi {

    private final CaseRepository cases;
    private final CaseRelationshipRepository relationships;

    CaseAccessService(CaseRepository cases, CaseRelationshipRepository relationships) {
        this.cases = cases;
        this.relationships = relationships;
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
