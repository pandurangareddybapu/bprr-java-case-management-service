package com.bprr.casemanagement.documents.domain;

import com.bprr.casemanagement.documents.api.DocumentStatus;
import com.bprr.casemanagement.shared.AuditableEntity;
import com.bprr.casemanagement.shared.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

/**
 * A document of a case. Its versions hold the files; uploading the same file name to the same case
 * again adds a version instead of a second document.
 */
@Entity
@Table(name = "documents")
public class Document extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false, updatable = false)
    private Long caseId;

    @Column(name = "file_name", nullable = false, length = 255, updatable = false)
    private String fileName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentStatus status = DocumentStatus.ACTIVE;

    @Column(name = "current_version", nullable = false)
    private int currentVersion;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by", length = 100)
    private String deletedBy;

    @Version
    private long version;

    protected Document() {
    }

    public Document(Long caseId, String fileName) {
        this.caseId = caseId;
        this.fileName = fileName;
    }

    /** @return the number of the new version */
    public int addVersion() {
        if (status != DocumentStatus.ACTIVE) {
            throw new BusinessRuleException("Document %s is %s; it can no longer get new versions."
                    .formatted(fileName, status.name().toLowerCase()));
        }
        return ++currentVersion;
    }

    public void archive(Instant at) {
        if (status == DocumentStatus.DELETED) {
            throw new BusinessRuleException("Document %s is deleted.".formatted(fileName));
        }
        if (status == DocumentStatus.ACTIVE) {
            status = DocumentStatus.ARCHIVED;
            archivedAt = at;
        }
    }

    public void delete(Instant at, String by) {
        if (status != DocumentStatus.DELETED) {
            status = DocumentStatus.DELETED;
            deletedAt = at;
            deletedBy = by;
        }
    }

    public boolean isVisible() {
        return status != DocumentStatus.DELETED;
    }

    public Long getId() {
        return id;
    }

    public Long getCaseId() {
        return caseId;
    }

    public String getFileName() {
        return fileName;
    }

    public DocumentStatus getStatus() {
        return status;
    }

    public int getCurrentVersion() {
        return currentVersion;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public String getDeletedBy() {
        return deletedBy;
    }
}
