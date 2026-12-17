package com.bprr.casemanagement.cases.api.events;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

public record CaseResolvedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, String actor,
                                String assignee) implements CaseEvent {
}
