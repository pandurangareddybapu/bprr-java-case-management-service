package com.bprr.casemanagement.cases.api;

import com.bprr.casemanagement.shared.CaseId;

/**
 * Lets other modules add entries to a case's audit trail ({@code GET /cases/{id}/history}).
 * Joins the caller's transaction, so the entry commits together with the caller's change.
 */
public interface CaseActivityApi {

    /**
     * @param oldValue for example the removed file's name; may be null
     * @param newValue for example the added file's name and version; may be null
     */
    void record(CaseId caseId, CaseActivity activity, String oldValue, String newValue);
}
