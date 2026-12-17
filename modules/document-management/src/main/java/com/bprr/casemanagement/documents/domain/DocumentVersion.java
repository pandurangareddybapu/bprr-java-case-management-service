package com.bprr.casemanagement.documents.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One uploaded file of a document. Immutable; the uploader and time are the audit columns. */
@Entity
@Table(name = "document_versions")
public class DocumentVersion extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_id", nullable = false, updatable = false)
    private Long documentId;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    @Column(name = "original_name", nullable = false, length = 255, updatable = false)
    private String originalName;

    @Column(name = "stored_name", nullable = false, length = 255, updatable = false)
    private String storedName;

    @Column(length = 20, updatable = false)
    private String extension;

    @Column(name = "content_type", nullable = false, length = 150, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Column(nullable = false, length = 64, updatable = false)
    private String sha256;

    @Column(name = "storage_provider", nullable = false, length = 20, updatable = false)
    private String storageProvider;

    @Column(name = "object_key", nullable = false, unique = true, length = 500, updatable = false)
    private String objectKey;

    protected DocumentVersion() {
    }

    public DocumentVersion(Long documentId, int versionNumber, String originalName, String storedName, String extension,
                           String contentType, long sizeBytes, String sha256, String storageProvider, String objectKey) {
        this.documentId = documentId;
        this.versionNumber = versionNumber;
        this.originalName = originalName;
        this.storedName = storedName;
        this.extension = extension;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256;
        this.storageProvider = storageProvider;
        this.objectKey = objectKey;
    }

    public Long getId() {
        return id;
    }

    public Long getDocumentId() {
        return documentId;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getStoredName() {
        return storedName;
    }

    public String getExtension() {
        return extension;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getSha256() {
        return sha256;
    }

    public String getStorageProvider() {
        return storageProvider;
    }

    public String getObjectKey() {
        return objectKey;
    }
}
