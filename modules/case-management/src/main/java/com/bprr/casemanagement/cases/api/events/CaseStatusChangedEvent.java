package com.bprr.casemanagement.cases.api.events;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

public record CaseStatusChangedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber,
                                     String actor, CaseStatus from, CaseStatus to, String assignee, String comment)
        implements CaseEvent {
}
