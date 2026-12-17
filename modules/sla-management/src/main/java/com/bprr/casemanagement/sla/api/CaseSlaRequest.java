package com.bprr.casemanagement.sla.api;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;

/**
 * What the SLA module needs to know about a case to choose its policy.
 * Type, priority, severity and category are the case module's names, e.g. {@code CLAIM}, {@code HIGH}.
 *
 * @param startedAt when the clocks start (normally the case's creation time)
 */
public record CaseSlaRequest(
        CaseId caseId,
        String caseNumber,
        String caseType,
        String priority,
        String severity,
        String category,
        Instant startedAt) {
}
