/**
 * Public API of the SLA module: start and update SLA tracking for a case, and read its deadlines.
 * <p>
 * The SLA module never depends on Case Management, so case attributes (type, priority, status…)
 * travel here as plain names.
 */
@NamedInterface("api")
package com.bprr.casemanagement.sla.api;

import org.springframework.modulith.NamedInterface;
