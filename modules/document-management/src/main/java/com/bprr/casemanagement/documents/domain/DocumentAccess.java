package com.bprr.casemanagement.documents.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Who looked at or downloaded which document version, and when (append-only). */
@Entity
@Table(name = "document_access_history")
public class DocumentAccess {

    public enum Action {
        VIEW,
        DOWNLOAD
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_id", nullable = false, updatable = false)
    private Long documentId;

    @Column(name = "case_id", nullable = false, updatable = false)
    private Long caseId;

    @Column(name = "version_number", updatable = false)
    private Integer versionNumber;

    @Column(nullable = false, length = 100, updatable = false)
    private String username;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private Action action;

    @Column(name = "accessed_at", nullable = false, updatable = false)
    private Instant accessedAt;

    protected DocumentAccess() {
    }

    public DocumentAccess(Long documentId, Long caseId, Integer versionNumber, String username, Action action,
                          Instant accessedAt) {
        this.documentId = documentId;
        this.caseId = caseId;
        this.versionNumber = versionNumber;
        this.username = username;
        this.action = action;
        this.accessedAt = accessedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getDocumentId() {
        return documentId;
    }

    public Integer getVersionNumber() {
        return versionNumber;
    }

    public String getUsername() {
        return username;
    }

    public Action getAction() {
        return action;
    }

    public Instant getAccessedAt() {
        return accessedAt;
    }
}
