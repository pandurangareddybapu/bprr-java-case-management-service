package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.sla.api.CaseSlaStatus;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.cases.domain.AssignmentType;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.cases.domain.ParentCompletionRule;
import com.bprr.casemanagement.cases.domain.PartyRole;
import com.bprr.casemanagement.cases.domain.TaskStatus;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Output of the Case Management use cases (also the REST response bodies). */
public final class CaseViews {

    private CaseViews() {
    }

    public record CaseView(
            Long id,
            String caseNumber,
            String title,
            String description,
            CaseType type,
            String category,
            CaseStatus status,
            Set<CaseStatus> allowedNextStatuses,
            CasePriority priority,
            CaseSeverity severity,
            String assignee,
            Long teamId,
            Long parentCaseId,
            Instant dueAt,
            boolean overdue,
            Instant resolvedAt,
            Instant closedAt,
            Instant escalatedAt,
            Instant createdAt,
            String createdBy,
            Instant updatedAt,
            String updatedBy,
            long version,
            CaseSlaStatus sla) {
    }

    public record HistoryView(Long id, CaseEventType eventType, String oldValue, String newValue, String comment,
                              Instant createdAt, String createdBy) {
    }

    public record CommentView(Long id, String text, boolean internal, Instant createdAt, String createdBy) {
    }

    public record TaskView(Long id, Long caseId, String caseNumber, String title, String description,
                           TaskStatus status, String assignee, Instant dueAt, boolean overdue, Instant completedAt,
                           Instant createdAt, String createdBy) {
    }

    public record PartyView(Long id, String name, PartyRole role, String organisation, String email, String phone,
                            Instant createdAt, String createdBy) {
    }

    public record AssignmentView(Long id, String fromAssignee, String toAssignee, Long teamId, AssignmentType type,
                                 String reason, Instant assignedAt, String assignedBy) {
    }

    public record StatusChangeView(Long id, CaseStatus fromStatus, CaseStatus toStatus, String comment,
                                   Instant changedAt, String changedBy) {
    }

    public record WorkflowRuleView(CaseType caseType, ParentCompletionRule parentCompletionRule,
                                   boolean blockResolutionWithOpenTasks, boolean requireResolutionComment) {
    }

    public record WorkflowView(Long caseId, CaseStatus status, Set<CaseStatus> allowedNextStatuses,
                               WorkflowRuleView rules, long openTasks, long openChildCases,
                               List<StatusChangeView> history) {
    }

    public record CategoryView(String code, String name, String description, boolean active) {
    }

    public record TeamMemberView(String username, Set<String> skills, boolean available) {
    }

    public record TeamView(Long id, String name, String description, boolean active, List<TeamMemberView> members) {
    }

    public record RoutingRuleView(Long id, String name, int ruleOrder, CaseType caseType, String category,
                                  CaseSeverity severity, CasePriority priority, Long teamId, String requiredSkill,
                                  boolean active) {
    }
}
