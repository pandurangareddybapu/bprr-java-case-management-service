package com.bprr.casemanagement.escalation;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * {@code app.escalation.*}
 *
 * @param enabled     run the scheduled job
 * @param cron        when to look for overdue cases (Spring cron, with seconds)
 * @param notifyUsers usernames (e.g. supervisors) told about every escalation, besides the assignee
 */
@ConfigurationProperties("app.escalation")
public record EscalationProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("0 */15 * * * *") String cron,
        @DefaultValue List<String> notifyUsers) {
}
