package com.bprr.casemanagement.cases.api.events;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

/**
 * Something that happened to a case. Every event is immutable and carries an {@link #eventId()}
 * that listeners can use to detect duplicates.
 * <p>
 * These are in-process events: they never leave the application (no message broker).
 */
public sealed interface CaseEvent permits CaseCreatedEvent, CaseAssignedEvent, CaseReassignedEvent,
        CaseStatusChangedEvent, CaseEscalatedEvent, CaseResolvedEvent, CaseClosedEvent, TaskAssignedEvent {

    UUID eventId();

    Instant occurredAt();

    CaseId caseId();

    String caseNumber();

    /** Who caused the event ("system" for scheduled jobs). */
    String actor();
}
