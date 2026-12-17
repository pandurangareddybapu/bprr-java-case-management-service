package com.bprr.casemanagement.documents.application;

import com.bprr.casemanagement.cases.api.CaseAccessApi;
import com.bprr.casemanagement.cases.api.CaseActivity;
import com.bprr.casemanagement.cases.api.CaseActivityApi;
import com.bprr.casemanagement.cases.api.CaseSummary;
import com.bprr.casemanagement.documents.api.DocumentStatus;
import com.bprr.casemanagement.documents.api.events.DocumentDeletedEvent;
import com.bprr.casemanagement.documents.api.events.DocumentUploadedEvent;
import com.bprr.casemanagement.documents.application.DocumentViews.AccessView;
import com.bprr.casemanagement.documents.application.DocumentViews.DocumentContent;
import com.bprr.casemanagement.documents.application.DocumentViews.DocumentView;
import com.bprr.casemanagement.documents.application.DocumentViews.VersionView;
import com.bprr.casemanagement.documents.domain.Document;
import com.bprr.casemanagement.documents.domain.DocumentAccess;
import com.bprr.casemanagement.documents.domain.DocumentVersion;
import com.bprr.casemanagement.documents.domain.FileContent;
import com.bprr.casemanagement.documents.domain.FileNames;
import com.bprr.casemanagement.documents.domain.FileTypePolicy;
import com.bprr.casemanagement.documents.infrastructure.DocumentAccessRepository;
import com.bprr.casemanagement.documents.infrastructure.DocumentRepository;
import com.bprr.casemanagement.documents.infrastructure.DocumentVersionRepository;
import com.bprr.casemanagement.documents.infrastructure.storage.DocumentStorageService;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.shared.CurrentUser;
import com.bprr.casemanagement.shared.PageResponse;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import com.bprr.casemanagement.shared.StorageUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.FileNotFoundException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Case documents: validation, versions, storage, soft delete, archive and access history.
 * Every operation checks the case module's access rules first.
 */
@Service
@Transactional
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private final DocumentRepository documents;
    private final DocumentVersionRepository versions;
    private final DocumentAccessRepository accesses;
    private final DocumentStorageService storage;
    private final CaseAccessApi caseAccess;
    private final CaseActivityApi caseActivity;
    private final ApplicationEventPublisher events;
    private final CurrentUser currentUser;
    private final DocumentProperties properties;
    private final FileTypePolicy policy;
    private final Clock clock;

    DocumentService(DocumentRepository documents, DocumentVersionRepository versions, DocumentAccessRepository accesses,
                    DocumentStorageService storage, CaseAccessApi caseAccess, CaseActivityApi caseActivity,
                    ApplicationEventPublisher events, CurrentUser currentUser, DocumentProperties properties,
                    Clock clock) {
        this.documents = documents;
        this.versions = versions;
        this.accesses = accesses;
        this.storage = storage;
        this.caseAccess = caseAccess;
        this.caseActivity = caseActivity;
        this.events = events;
        this.currentUser = currentUser;
        this.properties = properties;
        this.policy = properties.policy();
        this.clock = clock;
    }

    // ---- upload --------------------------------------------------------------------------

    /** Uploads a file to a case: a new document, or a new version when the case has one with the same name. */
    public DocumentView upload(Long caseId, MultipartFile file) {
        CaseSummary caseSummary = requireModifiable(caseId);
        String fileName = FileNames.clean(file.getOriginalFilename());
        var document = documents.findCurrentByName(caseId, fileName)
                .orElseGet(() -> documents.save(new Document(caseId, fileName)));
        return storeVersion(caseSummary, document, fileName, file);
    }

    /** Uploads a new version of an existing document (whatever the uploaded file is called). */
    public DocumentView uploadVersion(Long documentId, MultipartFile file) {
        var document = requireVisible(documentId);
        CaseSummary caseSummary = requireModifiable(document.getCaseId());
        return storeVersion(caseSummary, document, FileNames.clean(file.getOriginalFilename()), file);
    }

    private DocumentView storeVersion(CaseSummary caseSummary, Document document, String uploadedName,
                                      MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessRuleException("The uploaded file is empty.");
        }
        if (file.getSize() > properties.maxSize().toBytes()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                    "The file is larger than the %d MB allowed.".formatted(properties.maxSize().toMegabytes()));
        }
        // The document's name decides the type, so every version of a document has the same type.
        String contentType = policy.check(document.getFileName(), head(file));
        int versionNumber = document.addVersion();
        documents.saveAndFlush(document);

        String extension = FileNames.extension(document.getFileName());
        String storedName = "v%d-%s%s".formatted(versionNumber, UUID.randomUUID(), extension == null ? "" : "." + extension);
        String objectKey = "cases/%d/documents/%d/%s".formatted(document.getCaseId(), document.getId(), storedName);
        MessageDigest digest = sha256();
        try (InputStream in = new DigestInputStream(file.getInputStream(), digest)) {
            storage.store(objectKey, new NoCloseInputStream(in), file.getSize(), contentType);
        } catch (IOException | RuntimeException e) {
            throw new StorageUnavailableException("The document store is not available; please try again later.", e);
        }
        // If the database transaction fails, remove the object so storage does not fill with orphans.
        afterRollback(() -> deleteQuietly(objectKey));

        versions.save(new DocumentVersion(document.getId(), versionNumber, uploadedName, storedName, extension,
                contentType, file.getSize(), HexFormat.of().formatHex(digest.digest()), storage.provider(), objectKey));
        caseActivity.record(CaseId.of(document.getCaseId()), CaseActivity.DOCUMENT_ADDED, null,
                versionNumber == 1 ? document.getFileName() : "%s (version %d)".formatted(document.getFileName(), versionNumber));
        events.publishEvent(new DocumentUploadedEvent(UUID.randomUUID(), Instant.now(clock), caseSummary.id(),
                caseSummary.caseNumber(), currentUser.username(), document.getId(), document.getFileName(), versionNumber));
        return toView(document, versions.findByDocumentIdAndVersionNumber(document.getId(), versionNumber).orElseThrow());
    }

    // ---- reading ---------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<DocumentView> list(Long caseId) {
        requireViewable(caseId);
        var docs = documents.findByCaseIdAndStatusNotOrderByCreatedAtAscIdAsc(caseId, DocumentStatus.DELETED);
        Map<Long, Map<Integer, DocumentVersion>> byDocument = versions.findByDocumentIdIn(docs.stream()
                        .map(Document::getId).toList()).stream()
                .collect(Collectors.groupingBy(DocumentVersion::getDocumentId,
                        Collectors.toMap(DocumentVersion::getVersionNumber, Function.identity())));
        return docs.stream()
                .map(d -> toView(d, byDocument.getOrDefault(d.getId(), Map.of()).get(d.getCurrentVersion())))
                .toList();
    }

    /** Document metadata; the look is recorded in the access history. */
    public DocumentView get(Long documentId) {
        var document = requireVisible(documentId);
        requireViewable(document.getCaseId());
        recordAccess(document, null, DocumentAccess.Action.VIEW);
        return toView(document, currentVersion(document));
    }

    @Transactional(readOnly = true)
    public List<VersionView> versions(Long documentId) {
        var document = requireVisible(documentId);
        requireViewable(document.getCaseId());
        return versions.findByDocumentIdOrderByVersionNumberDesc(documentId).stream()
                .map(DocumentService::toView).toList();
    }

    /**
     * The file of a version (the current one when {@code versionNumber} is null). Archived documents can
     * be downloaded; deleted ones cannot. The download is recorded in the access history.
     */
    public DocumentContent download(Long documentId, Integer versionNumber) {
        var document = requireVisible(documentId);
        requireViewable(document.getCaseId());
        int number = versionNumber != null ? versionNumber : document.getCurrentVersion();
        var version = versions.findByDocumentIdAndVersionNumber(documentId, number)
                .orElseThrow(() -> new ResourceNotFoundException("Version %d of document".formatted(number), documentId));
        try {
            var resource = storage.load(version.getObjectKey());
            recordAccess(document, number, DocumentAccess.Action.DOWNLOAD);
            return new DocumentContent(document.getFileName(), version.getContentType(), version.getSizeBytes(), resource);
        } catch (FileNotFoundException e) {
            throw new ResourceNotFoundException("Content of document", documentId);
        } catch (IOException | RuntimeException e) {
            throw new StorageUnavailableException("The document store is not available; please try again later.", e);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<AccessView> accessHistory(Long documentId, Pageable pageable) {
        var document = documents.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
        requireViewable(document.getCaseId());
        return PageResponse.of(accesses.findByDocumentId(documentId, pageable),
                a -> new AccessView(a.getId(), a.getVersionNumber(), a.getUsername(), a.getAction(), a.getAccessedAt()));
    }

    // ---- changes ---------------------------------------------------------------------------

    /** Soft delete: the document disappears from lists and downloads; its files are kept for audit. */
    public void delete(Long documentId) {
        var document = requireVisible(documentId);
        CaseSummary caseSummary = requireModifiable(document.getCaseId());
        document.delete(Instant.now(clock), currentUser.username());
        caseActivity.record(caseSummary.id(), CaseActivity.DOCUMENT_REMOVED, document.getFileName(), null);
        events.publishEvent(new DocumentDeletedEvent(UUID.randomUUID(), Instant.now(clock), caseSummary.id(),
                caseSummary.caseNumber(), currentUser.username(), document.getId(), document.getFileName()));
    }

    /** Makes a document read-only. */
    public DocumentView archive(Long documentId) {
        var document = requireVisible(documentId);
        CaseSummary caseSummary = requireModifiable(document.getCaseId());
        if (document.getStatus() == DocumentStatus.ACTIVE) {
            document.archive(Instant.now(clock));
            caseActivity.record(caseSummary.id(), CaseActivity.DOCUMENT_ARCHIVED, null, document.getFileName());
        }
        return toView(document, currentVersion(document));
    }

    /** For the case-scoped routes: the document must belong to that case. */
    @Transactional(readOnly = true)
    public Long requireInCase(Long caseId, Long documentId) {
        var document = requireVisible(documentId);
        if (!document.getCaseId().equals(caseId)) {
            throw new ResourceNotFoundException("Document", documentId);
        }
        return documentId;
    }

    // ---- helpers ---------------------------------------------------------------------------

    private CaseSummary requireViewable(Long caseId) {
        CaseId id = CaseId.of(caseId);
        if (!caseAccess.canView(id)) {
            throw new ResourceNotFoundException("Case", caseId);
        }
        return caseAccess.find(id).orElseThrow(() -> new ResourceNotFoundException("Case", caseId));
    }

    private CaseSummary requireModifiable(Long caseId) {
        CaseSummary summary = requireViewable(caseId);
        if (!caseAccess.canModify(summary.id())) {
            throw new BusinessRuleException("Case %s is %s; reopen it to change its documents."
                    .formatted(summary.caseNumber(), summary.status().name().toLowerCase()));
        }
        return summary;
    }

    private Document requireVisible(Long documentId) {
        return documents.findById(documentId).filter(Document::isVisible)
                .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
    }

    private DocumentVersion currentVersion(Document document) {
        return versions.findByDocumentIdAndVersionNumber(document.getId(), document.getCurrentVersion()).orElse(null);
    }

    private void recordAccess(Document document, Integer versionNumber, DocumentAccess.Action action) {
        accesses.save(new DocumentAccess(document.getId(), document.getCaseId(), versionNumber,
                currentUser.username(), action, Instant.now(clock)));
    }

    private static byte[] head(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(FileContent.HEAD_SIZE);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the upload", e);
        }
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
        } catch (IOException | RuntimeException e) {
            log.warn("Could not delete stored document {}", key, e);
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static DocumentView toView(Document d, DocumentVersion v) {
        return new DocumentView(d.getId(), d.getCaseId(), d.getFileName(), d.getStatus(), d.getCurrentVersion(),
                v == null ? null : v.getContentType(), v == null ? null : v.getExtension(),
                v == null ? 0 : v.getSizeBytes(), v == null ? null : v.getSha256(),
                v == null ? null : v.getStorageProvider(), d.getCreatedAt(), d.getCreatedBy(),
                v == null ? d.getUpdatedAt() : v.getCreatedAt(), v == null ? d.getUpdatedBy() : v.getCreatedBy(),
                d.getArchivedAt());
    }

    private static VersionView toView(DocumentVersion v) {
        return new VersionView(v.getVersionNumber(), v.getOriginalName(), v.getStoredName(), v.getExtension(),
                v.getContentType(), v.getSizeBytes(), v.getSha256(), v.getStorageProvider(), v.getCreatedAt(),
                v.getCreatedBy());
    }

    /** Storage clients may close the stream they get; the outer try-with-resources owns it. */
    private static final class NoCloseInputStream extends FilterInputStream {
        NoCloseInputStream(InputStream in) {
            super(in);
        }

        @Override
        public void close() {
        }
    }
}
