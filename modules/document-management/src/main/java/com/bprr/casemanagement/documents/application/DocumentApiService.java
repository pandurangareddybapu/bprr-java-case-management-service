package com.bprr.casemanagement.documents.application;

import com.bprr.casemanagement.documents.api.DocumentApi;
import com.bprr.casemanagement.documents.api.DocumentStatus;
import com.bprr.casemanagement.documents.api.DocumentSummary;
import com.bprr.casemanagement.documents.infrastructure.DocumentRepository;
import com.bprr.casemanagement.documents.infrastructure.DocumentVersionRepository;
import com.bprr.casemanagement.shared.CaseId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
class DocumentApiService implements DocumentApi {

    private final DocumentRepository documents;
    private final DocumentVersionRepository versions;

    DocumentApiService(DocumentRepository documents, DocumentVersionRepository versions) {
        this.documents = documents;
        this.versions = versions;
    }

    @Override
    public long countFor(CaseId caseId) {
        return documents.countByCaseIdAndStatusNot(caseId.value(), DocumentStatus.DELETED);
    }

    @Override
    public List<DocumentSummary> list(CaseId caseId) {
        return documents.findByCaseIdAndStatusNotOrderByCreatedAtAscIdAsc(caseId.value(), DocumentStatus.DELETED)
                .stream()
                .map(d -> {
                    var v = versions.findByDocumentIdAndVersionNumber(d.getId(), d.getCurrentVersion()).orElse(null);
                    return new DocumentSummary(d.getId(), caseId, d.getFileName(), d.getStatus(), d.getCurrentVersion(),
                            v == null ? null : v.getContentType(), v == null ? 0 : v.getSizeBytes(), d.getUpdatedAt());
                })
                .toList();
    }
}
