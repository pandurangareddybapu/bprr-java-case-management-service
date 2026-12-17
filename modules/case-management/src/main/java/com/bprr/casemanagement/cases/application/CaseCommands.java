package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.cases.domain.ParentCompletionRule;
import com.bprr.casemanagement.cases.domain.PartyRole;
import com.bprr.casemanagement.cases.domain.TaskStatus;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Set;

/** Input of the Case Management use cases (also the REST request bodies). */
public final class CaseCommands {

    private CaseCommands() {
    }

    /**
     * @param category optional category code (see {@code /api/v1/case-categories})
     * @param severity optional; MEDIUM when omitted
     * @param assignee optional; assigns the case straight away
     * @param teamId   optional; routes the case within this team when no assignee is given
     */
    public record CreateCase(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 4000) String description,
            @NotNull CaseType type,
            @Size(max = 50) String category,
            @NotNull CasePriority priority,
            CaseSeverity severity,
            @Size(max = 100) String assignee,
            Long teamId) {
    }

    /** Replaces the editable details. Omitted severity and category are left unchanged. */
    public record UpdateCase(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 4000) String description,
            @NotNull CaseType type,
            @NotNull CasePriority priority,
            CaseSeverity severity,
            @Size(max = 50) String category) {
    }

    public record ChangeStatus(
            @NotNull CaseStatus status,
            @Size(max = 1000) String comment) {
    }

    /** Assign an unassigned case. Without an assignee, routing rules choose one (within teamId if given). */
    public record Assign(
            @Size(max = 100) String assignee,
            Long teamId,
            @JsonAlias("comment") @Size(max = 1000) String reason) {
    }

    /** Move an assigned case to someone else. Without an assignee, routing rules choose one. */
    public record Reassign(
            @Size(max = 100) String assignee,
            Long teamId,
            @NotBlank @Size(max = 1000) String reason) {
    }

    public record SetParent(@NotNull Long parentCaseId) {
    }

    public record AddComment(
            @NotBlank @Size(max = 4000) String text,
            Boolean internal) {

        /** {@code internal} is optional and defaults to false (an external comment). */
        public AddComment {
            internal = Boolean.TRUE.equals(internal);
        }
    }

    public record CreateTask(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description,
            @Size(max = 100) String assignee,
            @Future Instant dueAt) {
    }

    /** Partial update of a task: fields left null are not changed. */
    public record UpdateTask(
            TaskStatus status,
            @Size(max = 100) String assignee) {
    }

    public record AddParty(
            @NotBlank @Size(max = 200) String name,
            @NotNull PartyRole role,
            @Size(max = 200) String organisation,
            @Email @Size(max = 254) String email,
            @Size(max = 50) String phone) {
    }

    public record SaveCategory(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{1,50}") String code,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            Boolean active) {
    }

    public record UpdateWorkflowRule(
            @NotNull ParentCompletionRule parentCompletionRule,
            Boolean blockResolutionWithOpenTasks,
            Boolean requireResolutionComment) {
    }

    public record SaveTeam(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            Boolean active) {
    }

    public record PutTeamMember(
            Set<@Size(max = 50) String> skills,
            Boolean available) {
    }

    /** Empty criteria match any case. */
    public record SaveRoutingRule(
            @NotBlank @Size(max = 100) String name,
            @NotNull Integer ruleOrder,
            CaseType caseType,
            @Size(max = 50) String category,
            CaseSeverity severity,
            CasePriority priority,
            @NotNull Long teamId,
            @Size(max = 50) String requiredSkill,
            Boolean active) {
    }
}
