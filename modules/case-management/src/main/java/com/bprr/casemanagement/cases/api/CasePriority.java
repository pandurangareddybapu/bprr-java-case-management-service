package com.bprr.casemanagement.cases.api;


/**
 * How urgent a case is. Each priority still carries a default resolution SLA; this moves to
 * configurable SLA policies in the SLA Management module.
 */
/** How urgent a case is. The SLA targets for each priority are configured in the SLA module. */
public enum CasePriority {
    CRITICAL,
    HIGH,
    MEDIUM,
    LOW
}
