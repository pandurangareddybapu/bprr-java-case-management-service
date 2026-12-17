package com.bprr.casemanagement.notification;

import com.bprr.casemanagement.domain.CaseStatus;
import com.bprr.casemanagement.domain.NotificationType;
import com.bprr.casemanagement.escalation.EscalationProperties;
import com.bprr.casemanagement.event.CaseDomainEvent;
import com.bprr.casemanagement.event.CaseDomainEvent.CaseAssigned;
import com.bprr.casemanagement.event.CaseDomainEvent.CaseCreated;
import com.bprr.casemanagement.event.CaseDomainEvent.CaseEscalated;
import com.bprr.casemanagement.event.CaseDomainEvent.CaseStatusChanged;
import com.bprr.casemanagement.event.CaseDomainEvent.TaskAssigned;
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
    public void on(CaseDomainEvent event) {
        try {
            switch (event) {
                case CaseAssigned e -> notifyUnlessActor(e.assignee(), e, NotificationType.CASE_ASSIGNED,
                        "Case %s was assigned to you by %s.".formatted(e.caseNumber(), e.actor()));
                // A move to ASSIGNED always comes with an assignment, which has its own notification.
                case CaseStatusChanged e when e.to() == CaseStatus.ASSIGNED -> {
                }
                case CaseStatusChanged e -> notifyUnlessActor(e.assignee(), e, NotificationType.STATUS_CHANGED,
                        "Case %s moved from %s to %s (by %s).".formatted(e.caseNumber(), e.from(), e.to(), e.actor()));
                case CaseEscalated e -> {
                    var recipients = new LinkedHashSet<String>();
                    if (e.assignee() != null) {
                        recipients.add(e.assignee());
                    }
                    recipients.addAll(escalation.notifyUsers());
                    String message = "Case %s is overdue (due %s) and has been escalated."
                            .formatted(e.caseNumber(), e.dueAt());
                    recipients.forEach(r -> notifyUnlessActor(r, e, NotificationType.CASE_ESCALATED, message));
                }
                case TaskAssigned e -> notifyUnlessActor(e.assignee(), e, NotificationType.TASK_ASSIGNED,
                        "Task \"%s\" on case %s was assigned to you.".formatted(e.taskTitle(), e.caseNumber()));
                case CaseCreated e -> {
                    // Nothing to tell anyone yet; an assignment on creation sends its own event.
                }
            }
        } catch (RuntimeException ex) {
            log.error("Could not create notifications for {}", event, ex);
        }
    }

    private void notifyUnlessActor(String recipient, CaseDomainEvent event, NotificationType type, String message) {
        if (recipient != null && !Objects.equals(recipient, event.actor())) {
            notifications.notify(recipient, event.caseId(), event.caseNumber(), type, message);
        }
    }
}
