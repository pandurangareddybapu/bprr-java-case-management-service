package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.events.CaseAssignedEvent;
import com.bprr.casemanagement.cases.api.events.CaseClosedEvent;
import com.bprr.casemanagement.cases.api.events.CaseCreatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEscalatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseReassignedEvent;
import com.bprr.casemanagement.cases.api.events.CaseResolvedEvent;
import com.bprr.casemanagement.cases.api.events.CaseStatusChangedEvent;
import com.bprr.casemanagement.cases.api.events.TaskAssignedEvent;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.CaseTask;
import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.shared.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Builds and publishes the module's events. Listeners in other modules react after commit. */
@Component
class CaseEventPublisher {

    private final ApplicationEventPublisher events;
    private final CurrentUser currentUser;
    private final Clock clock;

    CaseEventPublisher(ApplicationEventPublisher events, CurrentUser currentUser, Clock clock) {
        this.events = events;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    void created(CaseFile c, Long parentCaseId) {
        events.publishEvent(new CaseCreatedEvent(id(), now(), caseId(c), c.getCaseNumber(), actor(), c.getType(),
                c.getPriority(), c.getSeverity(), c.getCategoryCode(), parentCaseId == null ? null : CaseId.of(parentCaseId)));
    }

    void assigned(CaseFile c, boolean automatic) {
        events.publishEvent(new CaseAssignedEvent(id(), now(), caseId(c), c.getCaseNumber(), actor(),
                c.getAssignee(), c.getTeamId(), automatic));
    }

    void reassigned(CaseFile c, String previousAssignee, String reason) {
        events.publishEvent(new CaseReassignedEvent(id(), now(), caseId(c), c.getCaseNumber(), actor(),
                previousAssignee, c.getAssignee(), c.getTeamId(), reason));
    }

    void statusChanged(CaseFile c, CaseStatus from, CaseStatus to, String comment) {
        events.publishEvent(new CaseStatusChangedEvent(id(), now(), caseId(c), c.getCaseNumber(), actor(), from, to,
                c.getAssignee(), comment));
        switch (to) {
            case RESOLVED -> events.publishEvent(
                    new CaseResolvedEvent(id(), now(), caseId(c), c.getCaseNumber(), actor(), c.getAssignee()));
            case CLOSED -> events.publishEvent(
                    new CaseClosedEvent(id(), now(), caseId(c), c.getCaseNumber(), actor(), c.getAssignee()));
            default -> { }
        }
    }

    void escalated(CaseFile c, String reason) {
        events.publishEvent(new CaseEscalatedEvent(id(), now(), caseId(c), c.getCaseNumber(), actor(),
                c.getAssignee(), c.getTeamId(), reason));
    }

    void taskAssigned(CaseTask task) {
        CaseFile c = task.getCaseFile();
        events.publishEvent(new TaskAssignedEvent(id(), now(), caseId(c), c.getCaseNumber(), actor(), task.getId(),
                task.getTitle(), task.getAssignee()));
    }

    private static UUID id() {
        return UUID.randomUUID();
    }

    private Instant now() {
        return Instant.now(clock);
    }

    private String actor() {
        return currentUser.username();
    }

    private static CaseId caseId(CaseFile c) {
        return CaseId.of(c.getId());
    }
}
