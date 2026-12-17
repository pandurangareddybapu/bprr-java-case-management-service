package com.bprr.casemanagement.domain;

import java.time.Duration;

/** Case priority. Each priority carries the SLA used to compute the case due date. */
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
