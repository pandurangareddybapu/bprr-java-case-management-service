package com.bprr.casemanagement.notifications.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * {@code app.escalation.*}
 *
 * @param notifyUsers the {@code ESCALATION_CONTACTS} of notification triggers, e.g. supervisors
 */
@ConfigurationProperties("app.escalation")
public record EscalationProperties(@DefaultValue List<String> notifyUsers) {
}
