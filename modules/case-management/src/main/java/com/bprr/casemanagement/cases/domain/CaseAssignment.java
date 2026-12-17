package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** One entry in a case's assignment history. Append-only. */
@Entity
@Table(name = "case_assignments")
public class CaseAssignment extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false, updatable = false)
    private Long caseId;

    @Column(name = "from_assignee", length = 100, updatable = false)
    private String fromAssignee;

    @Column(name = "to_assignee", length = 100, updatable = false)
    private String toAssignee;

    @Column(name = "team_id", updatable = false)
    private Long teamId;

    @Enumerated(EnumType.STRING)
    @Column(name = "assignment_type", nullable = false, length = 20, updatable = false)
    private AssignmentType assignmentType;

    @Column(length = 1000, updatable = false)
    private String reason;

    protected CaseAssignment() {
        // for JPA
    }

    public CaseAssignment(Long caseId, String fromAssignee, String toAssignee, Long teamId,
                          AssignmentType assignmentType, String reason) {
        this.caseId = caseId;
        this.fromAssignee = fromAssignee;
        this.toAssignee = toAssignee;
        this.teamId = teamId;
        this.assignmentType = assignmentType;
        this.reason = reason;
    }

    public Long getId() {
        return id;
    }

    public Long getCaseId() {
        return caseId;
    }

    public String getFromAssignee() {
        return fromAssignee;
    }

    public String getToAssignee() {
        return toAssignee;
    }

    public Long getTeamId() {
        return teamId;
    }

    public AssignmentType getAssignmentType() {
        return assignmentType;
    }

    public String getReason() {
        return reason;
    }
}
