package com.bprr.casemanagement.cases.api.events;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

/** A case moved from one assignee to another. */
public record CaseReassignedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, String actor,
                                  String previousAssignee, String assignee, Long teamId, String reason)
        implements CaseEvent {
}
