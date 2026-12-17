package com.bprr.casemanagement.notifications.application;

import com.bprr.casemanagement.cases.api.CaseAccessApi;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseSummary;
import com.bprr.casemanagement.cases.api.events.CaseAssignedEvent;
import com.bprr.casemanagement.cases.api.events.CaseClosedEvent;
import com.bprr.casemanagement.cases.api.events.CaseCreatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEscalatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEvent;
import com.bprr.casemanagement.cases.api.events.CaseReassignedEvent;
import com.bprr.casemanagement.cases.api.events.CaseResolvedEvent;
import com.bprr.casemanagement.cases.api.events.CaseStatusChangedEvent;
import com.bprr.casemanagement.cases.api.events.TaskAssignedEvent;
import com.bprr.casemanagement.documents.api.events.DocumentEvent;
import com.bprr.casemanagement.documents.api.events.DocumentUploadedEvent;
import com.bprr.casemanagement.notifications.domain.NotificationType;
import com.bprr.casemanagement.shared.CurrentUser;
import com.bprr.casemanagement.sla.api.events.SlaApproachingEvent;
import com.bprr.casemanagement.sla.api.events.SlaBreachedEvent;
import com.bprr.casemanagement.sla.api.events.SlaEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Listens to case, SLA and document events and notifies people. Runs after the change committed, on the
 * notification thread pool, in its own transaction.
 * <p>
 * Each event is stored in the event publication registry until this listener succeeds. If it fails
 * (it lets errors through on purpose), the event is handed to it again later; deliveries already made
 * for that event are skipped, so nobody is notified twice.
 */
@Component
class EventNotificationListener {

    /** Status changes with their own notification type. */
    private static final Set<CaseStatus> OWN_TYPE = EnumSet.of(CaseStatus.ASSIGNED, CaseStatus.ESCALATED,
            CaseStatus.RESOLVED, CaseStatus.CLOSED);

    private final NotificationDispatcher dispatcher;
    private final CaseAccessApi cases;

    EventNotificationListener(NotificationDispatcher dispatcher, CaseAccessApi cases) {
        this.dispatcher = dispatcher;
        this.cases = cases;
    }

    @Async("notificationExecutor")
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(CaseEvent event) {
        Map<String, String> vars = new HashMap<>();
        NotificationType type;
        String assignee = null;
        String previous = null;
        switch (event) {
            case CaseCreatedEvent e -> {
                type = NotificationType.CASE_CREATED;
                vars.put("caseType", e.type().name());
                vars.put("priority", e.priority().name());
                vars.put("severity", e.severity().name());
                vars.put("category", e.category());
            }
            case CaseAssignedEvent e -> {
                type = NotificationType.CASE_ASSIGNED;
                assignee = e.assignee();
                vars.put("automatic", Boolean.toString(e.automatic()));
            }
            case CaseReassignedEvent e -> {
                type = NotificationType.CASE_REASSIGNED;
                assignee = e.assignee();
                previous = e.previousAssignee();
                vars.put("reason", e.reason());
            }
            case CaseStatusChangedEvent e -> {
                if (OWN_TYPE.contains(e.to())) {
                    return;
                }
                type = NotificationType.STATUS_CHANGED;
                assignee = e.assignee();
                vars.put("fromStatus", e.from() == null ? "" : e.from().name());
                vars.put("toStatus", e.to().name());
                vars.put("comment", e.comment());
            }
            case CaseEscalatedEvent e -> {
                type = NotificationType.CASE_ESCALATED;
                assignee = e.assignee();
                vars.put("reason", e.reason());
            }
            case CaseResolvedEvent e -> {
                type = NotificationType.CASE_RESOLVED;
                assignee = e.assignee();
            }
            case CaseClosedEvent e -> {
                type = NotificationType.CASE_CLOSED;
                assignee = e.assignee();
            }
            case TaskAssignedEvent e -> {
                type = NotificationType.TASK_ASSIGNED;
                assignee = e.assignee();
                vars.put("taskTitle", e.taskTitle());
            }
        }
        dispatcher.dispatch(new NotificationRequest(event.eventId(), type, event.caseId().value(), event.caseNumber(),
                event.actor(), assignee, previous, List.of(), vars));
    }

    /** New documents and new versions; deletions are only recorded in the case's history. */
    @Async("notificationExecutor")
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(DocumentEvent event) {
        if (!(event instanceof DocumentUploadedEvent e)) {
            return;
        }
        String assignee = cases.find(e.caseId()).map(CaseSummary::assignee).orElse(null);
        Map<String, String> vars = new HashMap<>();
        vars.put("fileName", e.fileName());
        vars.put("versionNumber", Integer.toString(e.versionNumber()));
        vars.put("documentId", e.documentId().toString());
        dispatcher.dispatch(new NotificationRequest(e.eventId(), NotificationType.DOCUMENT_UPLOADED, e.caseId().value(),
                e.caseNumber(), e.actor(), assignee, null, List.of(), vars));
    }

    /**
     * A breach that escalates the case leaves the assignee out here: they hear about it through the
     * case escalation itself.
     */
    @Async("notificationExecutor")
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(SlaEvent event) {
        boolean escalates = event instanceof SlaBreachedEvent b && b.escalateCase();
        String assignee = escalates ? null : cases.find(event.caseId()).map(CaseSummary::assignee).orElse(null);
        NotificationType type = switch (event) {
            case SlaApproachingEvent e -> NotificationType.SLA_APPROACHING;
            case SlaBreachedEvent e -> NotificationType.SLA_BREACHED;
        };
        Map<String, String> vars = new HashMap<>();
        vars.put("slaKind", event.kind().name().toLowerCase());
        vars.put("deadline", event.deadline().toString());
        vars.put("thresholdPercent", Integer.toString(event.thresholdPercent()));
        vars.put("level", Integer.toString(event.level()));
        dispatcher.dispatch(new NotificationRequest(event.eventId(), type, event.caseId().value(), event.caseNumber(),
                CurrentUser.SYSTEM, assignee, null, event.notifyUsers(), vars));
    }
}
