package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.sla.api.events.SlaBreachedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Moves a case to ESCALATED when the SLA module reports a breach whose escalation level asks for it.
 * Runs after the SLA change committed, in its own transaction. A failure (for example a user saving the
 * same case at that moment) is let through: the event stays in the event publication registry and is
 * handed to this listener again. Escalating is idempotent, so a repeat does no harm.
 */
@Component
class SlaBreachListener {

    private static final Logger log = LoggerFactory.getLogger(SlaBreachListener.class);

    private final CaseWorkflowService workflow;

    SlaBreachListener(CaseWorkflowService workflow) {
        this.workflow = workflow;
    }

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(SlaBreachedEvent event) {
        if (!event.escalateCase()) {
            return;
        }
        boolean escalated = workflow.escalate(event.caseId().value(),
                "SLA breached: %s deadline %s missed".formatted(event.kind().name().toLowerCase(), event.deadline()));
        if (!escalated) {
            log.debug("Case {} was not escalated (already escalated or no longer open)", event.caseNumber());
        }
    }
}
