package com.bprr.casemanagement.service;

import com.bprr.casemanagement.domain.CaseEventType;
import com.bprr.casemanagement.domain.CaseFile;
import com.bprr.casemanagement.domain.CaseHistory;
import com.bprr.casemanagement.exception.ResourceNotFoundException;
import com.bprr.casemanagement.repository.CaseHistoryRepository;
import com.bprr.casemanagement.repository.CaseRepository;
import org.springframework.stereotype.Component;

/** Shared by the case services: load a case or fail with 404, and append to its history. */
@Component
public class CaseLookup {

    private final CaseRepository cases;
    private final CaseHistoryRepository history;

    public CaseLookup(CaseRepository cases, CaseHistoryRepository history) {
        this.cases = cases;
        this.history = history;
    }

    public CaseFile require(Long caseId) {
        return cases.findById(caseId).orElseThrow(() -> new ResourceNotFoundException("Case", caseId));
    }

    public void record(CaseFile caseFile, CaseEventType type, String oldValue, String newValue, String comment) {
        history.save(new CaseHistory(caseFile, type, oldValue, newValue, comment));
    }
}
