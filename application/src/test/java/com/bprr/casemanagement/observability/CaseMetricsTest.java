package com.bprr.casemanagement.observability;

import com.bprr.casemanagement.domain.CasePriority;
import com.bprr.casemanagement.domain.CaseStatus;
import com.bprr.casemanagement.event.CaseDomainEvent;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class CaseMetricsTest {

    @Test
    void countsCaseEvents() {
        var registry = new SimpleMeterRegistry();
        var metrics = new CaseMetrics(registry);

        metrics.on(new CaseDomainEvent.CaseCreated(1L, "C-1", CasePriority.HIGH, "alice"));
        metrics.on(new CaseDomainEvent.CaseCreated(2L, "C-2", CasePriority.HIGH, "alice"));
        metrics.on(new CaseDomainEvent.CaseStatusChanged(1L, "C-1", CaseStatus.NEW, CaseStatus.ASSIGNED, "bob", "sam"));
        metrics.on(new CaseDomainEvent.CaseEscalated(1L, "C-1", "bob", Instant.now(), "system"));

        assertThat(registry.counter("cases.opened", "priority", "HIGH").count()).isEqualTo(2);
        assertThat(registry.counter("cases.status.changes", "to", "ASSIGNED").count()).isEqualTo(1);
        assertThat(registry.counter("cases.escalated").count()).isEqualTo(1);
    }
}
