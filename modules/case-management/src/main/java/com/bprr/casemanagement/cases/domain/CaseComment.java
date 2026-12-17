package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A comment (note) written on a case. Internal comments are for staff only. */
@Entity
@Table(name = "case_comments")
public class CaseComment extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false, updatable = false)
    private CaseFile caseFile;

    @Column(nullable = false, length = 4000)
    private String text;

    @Column(nullable = false)
    private boolean internal;

    protected CaseComment() {
        // for JPA
    }

    public CaseComment(CaseFile caseFile, String text, boolean internal) {
        this.caseFile = caseFile;
        this.text = text;
        this.internal = internal;
    }

    public Long getId() {
        return id;
    }

    public CaseFile getCaseFile() {
        return caseFile;
    }

    public String getText() {
        return text;
    }

    public boolean isInternal() {
        return internal;
    }
}
