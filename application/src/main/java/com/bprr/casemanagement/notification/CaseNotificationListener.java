package com.bprr.casemanagement.notification;

import com.bprr.casemanagement.cases.api.CaseAccessApi;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseSummary;
import com.bprr.casemanagement.sla.api.events.SlaApproachingEvent;
import com.bprr.casemanagement.sla.api.events.SlaBreachedEvent;
import com.bprr.casemanagement.sla.api.events.SlaEvent;
import com.bprr.casemanagement.cases.api.events.CaseAssignedEvent;
import com.bprr.casemanagement.cases.api.events.CaseClosedEvent;
import com.bprr.casemanagement.cases.api.events.CaseCreatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEscalatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEvent;
import com.bprr.casemanagement.cases.api.events.CaseReassignedEvent;
import com.bprr.casemanagement.cases.api.events.CaseResolvedEvent;
import com.bprr.casemanagement.cases.api.events.CaseStatusChangedEvent;
import com.bprr.casemanagement.cases.api.events.TaskAssignedEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.LinkedHashSet;
import java.util.Objects;

/**
 * Decides who hears about what. Runs only after the case change has committed, in its own
 * transaction, so a notification problem can never undo the change itself.
 * Nobody is notified about their own actions.
 */
@Component
public class CaseNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(CaseNotificationListener.class);

    private final NotificationService notifications;
    private final EscalationProperties escalation;
    private final CaseAccessApi cases;

    public CaseNotificationListener(NotificationService notifications, EscalationProperties escalation,
                                    CaseAccessApi cases) {
        this.notifications = notifications;
        this.escalation = escalation;
        this.cases = cases;
    }

    /**
     * SLA warnings and breaches go to the case's assignee and to the users the escalation level names.
     * A breach that escalates the case only goes to the level's users here: the assignee and the
     * escalation contacts hear about it through the case escalation itself.
     */
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(SlaEvent event) {
        try {
            var recipients = new LinkedHashSet<String>();
            boolean escalates = event instanceof SlaBreachedEvent b && b.escalateCase();
            if (!escalates) {
                cases.find(event.caseId()).map(CaseSummary::assignee).ifPresent(recipients::add);
            }
            recipients.addAll(event.notifyUsers());
            String what = event.kind().name().toLowerCase();
            NotificationType type = event instanceof SlaApproachingEvent
                    ? NotificationType.SLA_APPROACHING : NotificationType.SLA_BREACHED;
            String message = switch (event) {
                case SlaApproachingEvent e -> "Case %s has used %d%% of its %s SLA; due %s."
                        .formatted(e.caseNumber(), e.thresholdPercent(), what, e.deadline());
                case SlaBreachedEvent e -> "Case %s missed its %s SLA (due %s)."
                        .formatted(e.caseNumber(), what, e.deadline());
            };
            recipients.forEach(r -> notifications.notify(r, event.caseId().value(), event.caseNumber(), type, message));
        } catch (RuntimeException ex) {
            log.error("Could not create notifications for {}", event, ex);
        }
    }

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(CaseEvent event) {
        try {
            switch (event) {
                case CaseAssignedEvent e -> notifyUnlessActor(e.assignee(), e, NotificationType.CASE_ASSIGNED,
                        "Case %s was assigned to you by %s.".formatted(e.caseNumber(), e.actor()));
                case CaseReassignedEvent e -> notifyUnlessActor(e.assignee(), e, NotificationType.CASE_ASSIGNED,
                        "Case %s was reassigned to you by %s: %s".formatted(e.caseNumber(), e.actor(), e.reason()));
                // A move to ASSIGNED always comes with an assignment, which has its own notification.
                case CaseStatusChangedEvent e when e.to() == CaseStatus.ASSIGNED -> {
                }
                case CaseStatusChangedEvent e -> notifyUnlessActor(e.assignee(), e, NotificationType.STATUS_CHANGED,
                        "Case %s moved from %s to %s (by %s).".formatted(e.caseNumber(), e.from(), e.to(), e.actor()));
                case CaseEscalatedEvent e -> {
                    var recipients = new LinkedHashSet<String>();
                    if (e.assignee() != null) {
                        recipients.add(e.assignee());
                    }
                    recipients.addAll(escalation.notifyUsers());
                    String message = "Case %s has been escalated: %s".formatted(e.caseNumber(), e.reason());
                    recipients.forEach(r -> notifyUnlessActor(r, e, NotificationType.CASE_ESCALATED, message));
                }
                case TaskAssignedEvent e -> notifyUnlessActor(e.assignee(), e, NotificationType.TASK_ASSIGNED,
                        "Task \"%s\" on case %s was assigned to you.".formatted(e.taskTitle(), e.caseNumber()));
                // Created: an assignment on creation sends its own event.
                // Resolved/Closed: the status-change event already told the assignee.
                case CaseCreatedEvent e -> {
                }
                case CaseResolvedEvent e -> {
                }
                case CaseClosedEvent e -> {
                }
            }
        } catch (RuntimeException ex) {
            log.error("Could not create notifications for {}", event, ex);
        }
    }

    private void notifyUnlessActor(String recipient, CaseEvent event, NotificationType type, String message) {
        if (recipient != null && !Objects.equals(recipient, event.actor())) {
            notifications.notify(recipient, event.caseId().value(), event.caseNumber(), type, message);
        }
    }
}
