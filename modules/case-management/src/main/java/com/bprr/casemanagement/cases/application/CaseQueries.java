package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.stereotype.Component;

/** Loads cases for the module's services, applying the access rules of {@link CaseAccessPolicy}. */
@Component
public class CaseQueries {

    private final CaseRepository cases;
    private final CaseAccessPolicy access;

    CaseQueries(CaseRepository cases, CaseAccessPolicy access) {
        this.cases = cases;
        this.access = access;
    }

    /** A case the current user may see; otherwise 404, as if it did not exist. */
    public CaseFile require(Long caseId) {
        return cases.findById(caseId).filter(access::canSee)
                .orElseThrow(() -> new ResourceNotFoundException("Case", caseId));
    }

    /** A case without the access check: only for internal steps on a case the user already reached. */
    CaseFile load(Long caseId) {
        return cases.findById(caseId).orElseThrow(() -> new ResourceNotFoundException("Case", caseId));
    }
}
