package com.bprr.casemanagement.sla.application;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs the SLA monitor on a schedule; ShedLock makes sure only one instance runs it at a time. */
@Component
@ConditionalOnBooleanProperty(name = "app.sla.monitor.enabled", matchIfMissing = true)
class SlaMonitorJob {

    private final SlaMonitorService monitor;

    SlaMonitorJob(SlaMonitorService monitor) {
        this.monitor = monitor;
    }

    @Scheduled(cron = "${app.sla.monitor.cron:0 */5 * * * *}")
    @SchedulerLock(name = "sla-monitor", lockAtMostFor = "PT10M", lockAtLeastFor = "PT5S")
    void run() {
        monitor.runOnce();
    }
}
