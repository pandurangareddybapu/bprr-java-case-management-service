package com.bprr.casemanagement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssignCaseRequest(
        @NotBlank @Size(max = 100) String assignee,
        @Size(max = 1000) String comment) {
}
