package com.bprr.casemanagement.sla.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.sla.*}
 *
 * @param monitor the scheduled check for clocks crossing escalation levels
 */
@ConfigurationProperties("app.sla")
public record SlaProperties(@DefaultValue Monitor monitor) {

    /**
     * @param enabled run the monitor on a schedule
     * @param cron    when to run it (Spring cron, with seconds)
     */
    public record Monitor(@DefaultValue("true") boolean enabled, @DefaultValue("0 */5 * * * *") String cron) {
    }
}
