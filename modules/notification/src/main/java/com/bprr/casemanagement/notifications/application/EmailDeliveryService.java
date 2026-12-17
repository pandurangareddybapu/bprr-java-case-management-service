package com.bprr.casemanagement.notifications.application;

import com.bprr.casemanagement.notifications.domain.DeliveryStatus;
import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.infrastructure.EmailSender;
import com.bprr.casemanagement.notifications.infrastructure.NotificationDeliveryRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;

/**
 * Sends email deliveries and records every attempt. A failed attempt is retried with exponential
 * backoff until {@code app.notifications.retry.max-attempts}; then the delivery is GAVE_UP.
 */
@Service
public class EmailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryService.class);

    private final NotificationDeliveryRepository deliveries;
    private final EmailSender sender;
    private final NotificationProperties properties;
    private final MeterRegistry meters;
    private final TransactionTemplate transaction;
    private final Clock clock;

    EmailDeliveryService(NotificationDeliveryRepository deliveries, EmailSender sender,
                         NotificationProperties properties, MeterRegistry meters,
                         PlatformTransactionManager transactionManager, Clock clock) {
        this.deliveries = deliveries;
        this.sender = sender;
        this.properties = properties;
        this.meters = meters;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    /** Attempts one delivery now, if it is still waiting. Never throws. */
    public void deliver(Long deliveryId) {
        try {
            transaction.executeWithoutResult(s -> attempt(deliveryId));
        } catch (ObjectOptimisticLockingFailureException ex) {
            log.debug("Delivery {} was handled concurrently", deliveryId);
        } catch (RuntimeException ex) {
            log.warn("Could not process delivery {}", deliveryId, ex);
        }
    }

    /** Attempts every email delivery that is due. @return how many were attempted */
    public int deliverDue() {
        var due = deliveries.findDueIds(Instant.now(clock), PageRequest.of(0, 200));
        due.forEach(this::deliver);
        return due.size();
    }

    private void attempt(Long deliveryId) {
        var delivery = deliveries.findById(deliveryId).orElse(null);
        if (delivery == null || delivery.getChannel() != NotificationChannel.EMAIL || !delivery.isDeliverable()) {
            return;
        }
        Instant now = Instant.now(clock);
        DeliveryStatus status;
        try {
            sender.send(addressOf(delivery.getRecipient()), delivery.getSubject(), delivery.getBody());
            delivery.recordSuccess(now);
            status = DeliveryStatus.SENT;
        } catch (RuntimeException ex) {
            var retry = properties.retry();
            status = delivery.recordFailure(now, ex.getMessage(), retry.maxAttempts(), retry.firstDelay(),
                    retry.multiplier(), retry.maxDelay());
            log.warn("Email {} to {} failed (attempt {}): {}", delivery.getId(), delivery.getRecipient(),
                    delivery.getAttempts(), ex.getMessage());
        }
        meters.counter("notifications.delivery", "channel", "EMAIL", "status", status.name()).increment();
    }

    private String addressOf(String username) {
        return username.contains("@") ? username : username + "@" + properties.emailUserDomain();
    }
}
