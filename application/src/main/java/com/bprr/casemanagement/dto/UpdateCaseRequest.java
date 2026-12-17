package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.CasePriority;
import com.bprr.casemanagement.domain.CaseType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Replaces the editable details of a case. Status and assignee have their own endpoints. */
public record UpdateCaseRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 4000) String description,
        @NotNull CaseType type,
        @NotNull CasePriority priority) {
}
