package com.bprr.casemanagement.cases.api.events;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

/** A task inside a case was given to someone. */
public record TaskAssignedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, String actor,
                                Long taskId, String taskTitle, String assignee) implements CaseEvent {
}
