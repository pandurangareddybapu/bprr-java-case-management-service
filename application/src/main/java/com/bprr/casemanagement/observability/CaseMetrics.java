package com.bprr.casemanagement.observability;

import com.bprr.casemanagement.event.CaseDomainEvent;
import com.bprr.casemanagement.event.CaseDomainEvent.CaseCreated;
import com.bprr.casemanagement.event.CaseDomainEvent.CaseEscalated;
import com.bprr.casemanagement.event.CaseDomainEvent.CaseStatusChanged;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Business metrics, exported at {@code /actuator/prometheus}:
 * <ul>
 *   <li>{@code cases_opened_total{priority}} (not "created": Prometheus reserves that suffix)</li>
 *   <li>{@code cases_status_changes_total{to}}</li>
 *   <li>{@code cases_escalated_total}</li>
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
    public void on(CaseDomainEvent event) {
        switch (event) {
            case CaseCreated e -> registry.counter("cases.opened", "priority", e.priority().name()).increment();
            case CaseStatusChanged e -> registry.counter("cases.status.changes", "to", e.to().name()).increment();
            case CaseEscalated e -> registry.counter("cases.escalated").increment();
            default -> { }
        }
    }
}
