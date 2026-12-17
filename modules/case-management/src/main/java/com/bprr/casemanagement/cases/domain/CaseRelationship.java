package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Links a child case to its parent. A case has at most one parent; a parent may have many children. */
@Entity
@Table(name = "case_relationships")
public class CaseRelationship extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "parent_case_id", nullable = false)
    private Long parentCaseId;

    @Column(name = "child_case_id", nullable = false, unique = true, updatable = false)
    private Long childCaseId;

    protected CaseRelationship() {
        // for JPA
    }

    public CaseRelationship(Long parentCaseId, Long childCaseId) {
        this.parentCaseId = parentCaseId;
        this.childCaseId = childCaseId;
    }

    public Long getId() {
        return id;
    }

    public Long getParentCaseId() {
        return parentCaseId;
    }

    public void setParentCaseId(Long parentCaseId) {
        this.parentCaseId = parentCaseId;
    }

    public Long getChildCaseId() {
        return childCaseId;
    }
}
