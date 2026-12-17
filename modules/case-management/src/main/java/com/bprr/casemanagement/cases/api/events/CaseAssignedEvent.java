package com.bprr.casemanagement.cases.api.events;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

/**
 * A case without an assignee got one.
 *
 * @param automatic true when chosen by routing rules rather than by a person
 */
public record CaseAssignedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, String actor,
                                String assignee, Long teamId, boolean automatic) implements CaseEvent {
}
