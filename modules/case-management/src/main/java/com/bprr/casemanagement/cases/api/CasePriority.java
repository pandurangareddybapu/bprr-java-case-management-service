package com.bprr.casemanagement.cases.api;

import java.time.Duration;

/**
 * How urgent a case is. Each priority still carries a default resolution SLA; this moves to
 * configurable SLA policies in the SLA Management module.
 */
public enum CasePriority {
    CRITICAL(Duration.ofHours(24)),
    HIGH(Duration.ofDays(3)),
    MEDIUM(Duration.ofDays(5)),
    LOW(Duration.ofDays(10));

    private final Duration sla;

    CasePriority(Duration sla) {
        this.sla = sla;
    }

    public Duration sla() {
        return sla;
    }
}
