package com.bprr.casemanagement.documents.application;

import com.bprr.casemanagement.documents.api.DocumentStatus;
import com.bprr.casemanagement.documents.domain.DocumentAccess;
import org.springframework.core.io.Resource;

import java.time.Instant;

public final class DocumentViews {

    private DocumentViews() {
    }

    /**
     * A document with the details of its current version. {@code createdAt/By} is the first upload,
     * {@code updatedAt/By} the latest.
     */
    public record DocumentView(Long id, Long caseId, String fileName, DocumentStatus status, int currentVersion,
                               String contentType, String extension, long sizeBytes, String sha256,
                               String storageProvider, Instant createdAt, String createdBy, Instant updatedAt,
                               String updatedBy, Instant archivedAt) {
    }

    public record VersionView(int versionNumber, String originalName, String storedName, String extension,
                              String contentType, long sizeBytes, String sha256, String storageProvider,
                              Instant uploadedAt, String uploadedBy) {
    }

    public record AccessView(Long id, Integer versionNumber, String username, DocumentAccess.Action action,
                             Instant accessedAt) {
    }

    /** A file to send back: what it is, and its bytes. */
    public record DocumentContent(String fileName, String contentType, long sizeBytes, Resource resource) {
    }
}
