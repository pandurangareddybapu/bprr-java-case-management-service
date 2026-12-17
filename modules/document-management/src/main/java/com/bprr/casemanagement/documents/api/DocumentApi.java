package com.bprr.casemanagement.documents.api;

import com.bprr.casemanagement.shared.CaseId;

import java.util.List;

/** Read access to a case's documents for other modules. Deleted documents are left out. */
public interface DocumentApi {

    long countFor(CaseId caseId);

    List<DocumentSummary> list(CaseId caseId);
}
