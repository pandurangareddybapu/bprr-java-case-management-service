package com.bprr.casemanagement.platform.observability;

import com.bprr.casemanagement.cases.api.events.CaseCreatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEscalatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEvent;
import com.bprr.casemanagement.cases.api.events.CaseStatusChangedEvent;
import com.bprr.casemanagement.sla.api.events.SlaBreachedEvent;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Business metrics, exported at {@code /actuator/prometheus}:
 * <ul>
 *   <li>{@code cases_opened_total{priority}} (not "created": Prometheus reserves that suffix)</li>
 *   <li>{@code cases_status_changes_total{to}}</li>
 *   <li>{@code cases_escalated_total}</li>
 *   <li>{@code sla_breaches_total{kind}}</li>
 * </ul>
 * Counted after commit, so rolled-back changes are not counted.
 */
@Component
public class CaseMetrics {

    private final MeterRegistry registry;

    public CaseMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    @TransactionalEventListener
    public void on(CaseEvent event) {
        switch (event) {
            case CaseCreatedEvent e -> registry.counter("cases.opened", "priority", e.priority().name()).increment();
            case CaseStatusChangedEvent e -> registry.counter("cases.status.changes", "to", e.to().name()).increment();
            case CaseEscalatedEvent e -> registry.counter("cases.escalated").increment();
            default -> { }
        }
    }

    @TransactionalEventListener
    public void on(SlaBreachedEvent event) {
        registry.counter("sla.breaches", "kind", event.kind().name()).increment();
    }
}
