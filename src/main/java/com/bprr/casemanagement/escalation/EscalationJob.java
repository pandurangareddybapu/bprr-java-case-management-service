package com.bprr.casemanagement.escalation;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the SLA escalation on a schedule. When several instances run, each one runs the job;
 * that is safe (a case is escalated only once thanks to optimistic locking) but wasteful,
 * so add ShedLock before scaling out.
 */
@Component
@ConditionalOnBooleanProperty(name = "app.escalation.enabled", matchIfMissing = true)
public class EscalationJob {

    private final EscalationService escalation;

    public EscalationJob(EscalationService escalation) {
        this.escalation = escalation;
    }

    @Scheduled(cron = "${app.escalation.cron:0 */15 * * * *}")
    public void run() {
        escalation.escalateOverdueCases();
    }
}
