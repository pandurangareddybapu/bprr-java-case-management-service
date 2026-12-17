package com.bprr.casemanagement.document;

import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import com.bprr.casemanagement.cases.application.CaseHistoryService;
import com.bprr.casemanagement.cases.application.CaseQueries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Documents attached to a case: metadata in the database, bytes in {@link DocumentStorage}. */
@Service
@Transactional
public class CaseDocumentService {

    private static final Logger log = LoggerFactory.getLogger(CaseDocumentService.class);

    private final CaseDocumentRepository documents;
    private final DocumentStorage storage;
    private final CaseQueries cases;
    private final CaseHistoryService history;

    public CaseDocumentService(CaseDocumentRepository documents, DocumentStorage storage, CaseQueries cases,
                               CaseHistoryService history) {
        this.documents = documents;
        this.storage = storage;
        this.cases = cases;
        this.history = history;
    }

    public DocumentResponse upload(Long caseId, MultipartFile file) {
        var caseFile = cases.require(caseId);
        if (file.isEmpty()) {
            throw new BusinessRuleException("The uploaded file is empty.");
        }
        String fileName = cleanFileName(file.getOriginalFilename());
        String contentType = safeContentType(file.getContentType());

        DocumentStorage.StoredObject stored;
        try (var in = file.getInputStream()) {
            stored = storage.store("cases/" + caseId, in);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store the document", e);
        }
        // If the database transaction fails, remove the file so storage does not fill with orphans.
        afterRollback(() -> deleteQuietly(stored.key()));

        var document = documents.save(new CaseDocument(caseFile, fileName, contentType, stored.sizeBytes(),
                stored.sha256(), stored.key()));
        history.record(caseFile, CaseEventType.DOCUMENT_ADDED, null, fileName, null);
        return toResponse(document);
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(Long caseId) {
        cases.require(caseId);
        return documents.findByCaseFileIdOrderByCreatedAtAscIdAsc(caseId).stream().map(CaseDocumentService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public DocumentContent download(Long caseId, Long documentId) {
        var document = find(caseId, documentId);
        Resource resource = storage.load(document.getStorageKey());
        if (!resource.exists()) {
            throw new ResourceNotFoundException("Content of document", documentId);
        }
        return new DocumentContent(toResponse(document), resource);
    }

    public void delete(Long caseId, Long documentId) {
        var document = find(caseId, documentId);
        history.record(document.getCaseFile(), CaseEventType.DOCUMENT_REMOVED, document.getFileName(), null, null);
        documents.delete(document);
        // Only remove the bytes once the metadata delete has really been committed.
        String key = document.getStorageKey();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(key);
            }
        });
    }

    private CaseDocument find(Long caseId, Long documentId) {
        return documents.findByIdAndCaseFileId(documentId, caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
    }

    private void afterRollback(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    action.run();
                }
            }
        });
    }

    private void deleteQuietly(String key) {
        try {
            storage.delete(key);
        } catch (IOException e) {
            log.warn("Could not delete stored document {}", key, e);
        }
    }

    private static String safeContentType(String value) {
        try {
            return value == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : MediaType.parseMediaType(value).toString();
        } catch (IllegalArgumentException e) {
            return MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
    }

    /** Keeps only the file name part and strips characters that are unsafe in headers or paths. */
    static String cleanFileName(String original) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(original == null ? "" : original));
        name = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").strip();
        if (name.isEmpty()) {
            return "document";
        }
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    public record DocumentContent(DocumentResponse metadata, Resource resource) {
    }

    private static DocumentResponse toResponse(CaseDocument d) {
        return new DocumentResponse(d.getId(), d.getFileName(), d.getContentType(), d.getSizeBytes(), d.getSha256(),
                d.getCreatedAt(), d.getCreatedBy());
    }
}
