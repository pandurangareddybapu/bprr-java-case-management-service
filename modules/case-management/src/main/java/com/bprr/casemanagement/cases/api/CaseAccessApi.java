package com.bprr.casemanagement.cases.api;

import com.bprr.casemanagement.shared.CaseId;

import java.util.Optional;

/**
 * What other modules may ask about a case. Access checks live here, in the module that owns cases,
 * so every module applies the same rules.
 */
public interface CaseAccessApi {

    boolean exists(CaseId caseId);

    Optional<CaseSummary> find(CaseId caseId);

    /** Whether {@code username} may see the case and what belongs to it (documents, history…). */
    boolean canView(CaseId caseId, String username);

    /**
     * Whether {@code username} may change what belongs to the case (e.g. add or remove documents).
     * Closed cases are read-only until they are reopened.
     */
    boolean canModify(CaseId caseId, String username);
}
