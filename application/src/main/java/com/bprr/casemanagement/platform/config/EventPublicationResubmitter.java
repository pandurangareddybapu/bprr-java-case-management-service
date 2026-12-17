package com.bprr.casemanagement.platform.config;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * The transactional outbox without a broker: Spring Modulith stores every event for a transactional
 * listener in {@code event_publication}, in the same transaction as the change, and removes it once the
 * listener succeeds. A publication whose listener threw is marked failed; one that never finished
 * (for example the instance stopped) is marked failed by Modulith's staleness check
 * ({@code spring.modulith.events.staleness.*}). This job hands failed publications to their listeners
 * again. Listeners are idempotent, so a repeat is harmless.
 */
@Component
@ConditionalOnBooleanProperty(name = "app.events.resubmit.enabled", matchIfMissing = true)
class EventPublicationResubmitter {

    private static final Logger log = LoggerFactory.getLogger(EventPublicationResubmitter.class);
    private static final Duration MIN_AGE = Duration.ofMinutes(5);

    private final FailedEventPublications failed;

    EventPublicationResubmitter(FailedEventPublications failed) {
        this.failed = failed;
    }

    @Scheduled(cron = "${app.events.resubmit.cron:30 */5 * * * *}")
    @SchedulerLock(name = "event-publication-resubmit", lockAtMostFor = "PT10M")
    void resubmit() {
        log.debug("Resubmitting failed event publications older than {}", MIN_AGE);
        failed.resubmit(ResubmissionOptions.defaults().withMinAge(MIN_AGE).withBatchSize(100));
    }
}
