package com.bprr.casemanagement.event;

import com.bprr.casemanagement.domain.CasePriority;
import com.bprr.casemanagement.domain.CaseStatus;

import java.time.Instant;

/**
 * Things that happened to a case. Published by the services inside the transaction;
 * listeners (notifications, metrics) react to them after the transaction commits.
 */
public sealed interface CaseDomainEvent {

    Long caseId();

    String caseNumber();

    /** Who caused the event ("system" for scheduled jobs). */
    String actor();

    record CaseCreated(Long caseId, String caseNumber, CasePriority priority, String actor)
            implements CaseDomainEvent {
    }

    record CaseAssigned(Long caseId, String caseNumber, String previousAssignee, String assignee, String actor)
            implements CaseDomainEvent {
    }

    record CaseStatusChanged(Long caseId, String caseNumber, CaseStatus from, CaseStatus to, String assignee,
                             String actor) implements CaseDomainEvent {
    }

    record CaseEscalated(Long caseId, String caseNumber, String assignee, Instant dueAt, String actor)
            implements CaseDomainEvent {
    }

    record TaskAssigned(Long caseId, String caseNumber, Long taskId, String taskTitle, String assignee, String actor)
            implements CaseDomainEvent {
    }
}
