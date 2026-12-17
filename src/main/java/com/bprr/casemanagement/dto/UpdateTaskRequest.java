package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.TaskStatus;
import jakarta.validation.constraints.Size;

/** Partial update of a task: fields left null are not changed. */
public record UpdateTaskRequest(
        TaskStatus status,
        @Size(max = 100) String assignee) {
}
