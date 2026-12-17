package com.bprr.casemanagement.cases.api.events;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

public record CaseCreatedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, String actor,
                               CaseType type, CasePriority priority, CaseSeverity severity, String category,
                               CaseId parentCaseId) implements CaseEvent {
}
