package com.bprr.casemanagement.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * {@code app.escalation.*}
 *
 * @param notifyUsers usernames (e.g. supervisors) told about every case escalation, besides the assignee.
 *                    When escalation runs is configured by the SLA module ({@code app.sla.*}).
 */
@ConfigurationProperties("app.escalation")
public record EscalationProperties(@DefaultValue List<String> notifyUsers) {
}
