package com.bprr.casemanagement.notifications.application;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Retries failed emails (and any whose first attempt never ran) on a schedule, on one instance at a time. */
@Component
@ConditionalOnBooleanProperty(name = "app.notifications.retry.enabled", matchIfMissing = true)
class NotificationRetryJob {

    private final EmailDeliveryService email;

    NotificationRetryJob(EmailDeliveryService email) {
        this.email = email;
    }

    @Scheduled(cron = "${app.notifications.retry.cron:0 * * * * *}")
    @SchedulerLock(name = "notification-retry", lockAtMostFor = "PT10M")
    void run() {
        email.deliverDue();
    }
}
