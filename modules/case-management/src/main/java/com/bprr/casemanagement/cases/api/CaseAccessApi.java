package com.bprr.casemanagement.cases.api;

import com.bprr.casemanagement.shared.CaseId;

import java.util.Optional;

/** Synchronous, read-only access to cases for other modules. */
public interface CaseAccessApi {

    boolean exists(CaseId caseId);

    Optional<CaseSummary> find(CaseId caseId);
}
