package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;

/** Configurable workflow and closure rules for one case type (table {@code case_workflow}). */
@Entity
@Table(name = "case_workflow")
public class CaseWorkflowRule extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_type", nullable = false, unique = true, updatable = false, length = 30)
    private CaseType caseType;

    @Enumerated(EnumType.STRING)
    @Column(name = "parent_completion_rule", nullable = false, length = 30)
    private ParentCompletionRule parentCompletionRule = ParentCompletionRule.ALL_CHILDREN_CLOSED;

    @Column(name = "block_resolution_with_open_tasks", nullable = false)
    private boolean blockResolutionWithOpenTasks = true;

    @Column(name = "require_resolution_comment", nullable = false)
    private boolean requireResolutionComment;

    @Version
    private long version;

    protected CaseWorkflowRule() {
        // for JPA
    }

    public CaseWorkflowRule(CaseType caseType) {
        this.caseType = caseType;
    }

    /** The rules used for a case type that has no row: the defaults above. */
    public static CaseWorkflowRule defaultsFor(CaseType caseType) {
        return new CaseWorkflowRule(caseType);
    }

    public Long getId() {
        return id;
    }

    public CaseType getCaseType() {
        return caseType;
    }

    public ParentCompletionRule getParentCompletionRule() {
        return parentCompletionRule;
    }

    public void setParentCompletionRule(ParentCompletionRule parentCompletionRule) {
        this.parentCompletionRule = parentCompletionRule;
    }

    public boolean isBlockResolutionWithOpenTasks() {
        return blockResolutionWithOpenTasks;
    }

    public void setBlockResolutionWithOpenTasks(boolean blockResolutionWithOpenTasks) {
        this.blockResolutionWithOpenTasks = blockResolutionWithOpenTasks;
    }

    public boolean isRequireResolutionComment() {
        return requireResolutionComment;
    }

    public void setRequireResolutionComment(boolean requireResolutionComment) {
        this.requireResolutionComment = requireResolutionComment;
    }
}
