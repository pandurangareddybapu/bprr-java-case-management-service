package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.stereotype.Component;

/** Loads a case or fails with 404. */
@Component
public class CaseQueries {

    private final CaseRepository cases;

    public CaseQueries(CaseRepository cases) {
        this.cases = cases;
    }

    public CaseFile require(Long caseId) {
        return cases.findById(caseId).orElseThrow(() -> new ResourceNotFoundException("Case", caseId));
    }
}
