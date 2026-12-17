package com.bprr.casemanagement.sla.api.events;

import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.sla.api.SlaKind;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** An SLA clock crossed one of its policy's escalation levels. */
public sealed interface SlaEvent permits SlaApproachingEvent, SlaBreachedEvent {

    UUID eventId();

    Instant occurredAt();

    CaseId caseId();

    String caseNumber();

    SlaKind kind();

    /** The escalation level reached (1, 2, 3…). */
    int level();

    /** The level's threshold, in percent of the SLA target. */
    int thresholdPercent();

    Instant deadline();

    /** Extra people the level asks to tell, besides the assignee. */
    List<String> notifyUsers();
}
