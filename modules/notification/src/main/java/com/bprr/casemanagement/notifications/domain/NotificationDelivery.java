package com.bprr.casemanagement.notifications.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;

/**
 * One notification for one recipient on one channel, with its delivery state. The unique key
 * (event, recipient, channel) means an event handled twice is still delivered once.
 */
@Entity
@Table(name = "notification_delivery_history")
public class NotificationDelivery extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36, updatable = false)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private NotificationType type;

    @Column(nullable = false, length = 100, updatable = false)
    private String recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private NotificationChannel channel;

    @Column(name = "case_id", updatable = false)
    private Long caseId;

    @Column(name = "case_number", length = 30, updatable = false)
    private String caseNumber;

    @Column(length = 200, updatable = false)
    private String subject;

    @Column(nullable = false, length = 4000, updatable = false)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Version
    private long version;

    protected NotificationDelivery() {
    }

    public NotificationDelivery(String eventId, NotificationType type, String recipient, NotificationChannel channel,
                                Long caseId, String caseNumber, String subject, String body) {
        this.eventId = eventId;
        this.type = type;
        this.recipient = recipient;
        this.channel = channel;
        this.caseId = caseId;
        this.caseNumber = caseNumber;
        this.subject = subject;
        this.body = body.length() > 4000 ? body.substring(0, 3997) + "..." : body;
        this.status = DeliveryStatus.PENDING;
    }

    /** For channels delivered on the spot (in-app). */
    public void markSent(Instant at) {
        status = DeliveryStatus.SENT;
        sentAt = at;
        nextAttemptAt = null;
        lastError = null;
    }

    /** Waits a little before the retry job may pick it up, so the immediate attempt goes first. */
    public void scheduleFirstAttempt(Instant at) {
        nextAttemptAt = at;
    }

    public boolean isDeliverable() {
        return status == DeliveryStatus.PENDING || status == DeliveryStatus.FAILED;
    }

    public void recordSuccess(Instant at) {
        attempts++;
        markSent(at);
    }

    /**
     * Records a failed attempt and plans the next one with exponential backoff, or gives up.
     *
     * @return the new status
     */
    public DeliveryStatus recordFailure(Instant at, String error, int maxAttempts, Duration firstDelay,
                                        double multiplier, Duration maxDelay) {
        attempts++;
        lastError = error == null ? "unknown error" : error.substring(0, Math.min(error.length(), 1000));
        if (attempts >= maxAttempts) {
            status = DeliveryStatus.GAVE_UP;
            nextAttemptAt = null;
        } else {
            status = DeliveryStatus.FAILED;
            nextAttemptAt = at.plus(backoff(attempts, firstDelay, multiplier, maxDelay));
        }
        return status;
    }

    /** Delay after the n-th failed attempt: firstDelay × multiplier^(n−1), at most maxDelay. */
    public static Duration backoff(int failedAttempts, Duration firstDelay, double multiplier, Duration maxDelay) {
        double millis = firstDelay.toMillis() * Math.pow(multiplier, Math.max(0, failedAttempts - 1));
        return millis >= maxDelay.toMillis() ? maxDelay : Duration.ofMillis((long) millis);
    }

    /** Lets an administrator try a delivery that gave up again. */
    public void resetForRetry(Instant at) {
        if (status == DeliveryStatus.GAVE_UP || status == DeliveryStatus.FAILED) {
            status = DeliveryStatus.FAILED;
            nextAttemptAt = at;
        }
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public NotificationType getType() {
        return type;
    }

    public String getRecipient() {
        return recipient;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public Long getCaseId() {
        return caseId;
    }

    public String getCaseNumber() {
        return caseNumber;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
