package com.bprr.casemanagement.cases.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.cases.*}
 *
 * @param maxHierarchyDepth  how many levels a parent-child hierarchy may have
 * @param autoAssignOnCreate route new cases with routing rules when no assignee or team is given
 */
@ConfigurationProperties("app.cases")
public record CaseModuleProperties(
        @DefaultValue("5") int maxHierarchyDepth,
        @DefaultValue("true") boolean autoAssignOnCreate) {
}
