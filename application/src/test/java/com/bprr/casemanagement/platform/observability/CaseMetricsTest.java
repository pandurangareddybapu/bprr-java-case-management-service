package com.bprr.casemanagement.platform.observability;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.cases.api.events.CaseCreatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseEscalatedEvent;
import com.bprr.casemanagement.cases.api.events.CaseStatusChangedEvent;
import com.bprr.casemanagement.shared.CaseId;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CaseMetricsTest {

    @Test
    void countsCaseEvents() {
        var registry = new SimpleMeterRegistry();
        var metrics = new CaseMetrics(registry);
        var now = Instant.now();

        metrics.on(new CaseCreatedEvent(UUID.randomUUID(), now, CaseId.of(1), "C-1", "alice",
                CaseType.CLAIM, CasePriority.HIGH, CaseSeverity.MEDIUM, null, null));
        metrics.on(new CaseCreatedEvent(UUID.randomUUID(), now, CaseId.of(2), "C-2", "alice",
                CaseType.CLAIM, CasePriority.HIGH, CaseSeverity.MEDIUM, null, null));
        metrics.on(new CaseStatusChangedEvent(UUID.randomUUID(), now, CaseId.of(1), "C-1", "sam",
                CaseStatus.NEW, CaseStatus.ASSIGNED, "bob", null));
        metrics.on(new CaseEscalatedEvent(UUID.randomUUID(), now, CaseId.of(1), "C-1", "system",
                "bob", null, "SLA breached"));

        assertThat(registry.counter("cases.opened", "priority", "HIGH").count()).isEqualTo(2);
        assertThat(registry.counter("cases.status.changes", "to", "ASSIGNED").count()).isEqualTo(1);
        assertThat(registry.counter("cases.escalated").count()).isEqualTo(1);
    }
}
