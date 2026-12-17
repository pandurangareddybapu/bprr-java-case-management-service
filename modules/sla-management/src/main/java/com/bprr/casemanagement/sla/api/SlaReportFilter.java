package com.bprr.casemanagement.sla.api;

import java.time.Instant;

/**
 * Filters for SLA reports. Every field is optional. The period applies to clocks met and breaches
 * detected; counts of open clocks are always "now". Case attributes are the case module's names.
 */
public record SlaReportFilter(Instant from, Instant to, String caseType, String priority, String severity,
                              String category) {

    public static SlaReportFilter none() {
        return new SlaReportFilter(null, null, null, null, null, null);
    }
}
