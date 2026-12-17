package com.bprr.casemanagement.sla.api.events;

import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.sla.api.SlaKind;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A level at or above 100% was crossed: the deadline was missed.
 *
 * @param escalateCase the level asks Case Management to move the case to ESCALATED
 */
public record SlaBreachedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, SlaKind kind,
                               int level, int thresholdPercent, Instant deadline, List<String> notifyUsers,
                               boolean escalateCase) implements SlaEvent {
}
