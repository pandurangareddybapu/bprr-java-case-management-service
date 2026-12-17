package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.CaseStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeStatusRequest(
        @NotNull CaseStatus status,
        @Size(max = 1000) String comment) {
}
