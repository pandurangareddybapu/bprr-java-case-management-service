package com.bprr.casemanagement.notification;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.events.CaseAssignedEvent;
import com.bprr.casemanagement.cases.api.events.CaseClosedEvent;
import com.bprr.casemanagement.cases.api.events.CaseCreatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEscalatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEvent;
import com.bprr.casemanagement.cases.api.events.CaseReassignedEvent;
import com.bprr.casemanagement.cases.api.events.CaseResolvedEvent;
import com.bprr.casemanagement.cases.api.events.CaseStatusChangedEvent;
import com.bprr.casemanagement.cases.api.events.TaskAssignedEvent;

import com.bprr.casemanagement.escalation.EscalationProperties;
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

    public CaseNotificationListener(NotificationService notifications, EscalationProperties escalation) {
        this.notifications = notifications;
        this.escalation = escalation;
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
