package com.bprr.casemanagement.sla.api.events;

import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.sla.api.SlaKind;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A level below 100% was crossed: the deadline is getting close. */
public record SlaApproachingEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, SlaKind kind,
                                  int level, int thresholdPercent, Instant deadline, List<String> notifyUsers)
        implements SlaEvent {
}
