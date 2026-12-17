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

import java.time.Instant;

/** An in-app message for one user, e.g. "CASE-2026-000012 was assigned to you". */
@Entity
@Table(name = "notifications")
public class Notification extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String recipient;

    @Column(name = "case_id")
    private Long caseId;

    @Column(name = "case_number", length = 30)
    private String caseNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    @Column(nullable = false, length = 1000)
    private String message;

    /** The event that caused it; with the recipient, unique. */
    @Column(name = "event_id", length = 36)
    private String eventId;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(String eventId, String recipient, Long caseId, String caseNumber, NotificationType type,
                        String message) {
        this.eventId = eventId;
        this.recipient = recipient;
        this.caseId = caseId;
        this.caseNumber = caseNumber;
        this.type = type;
        this.message = message.length() > 1000 ? message.substring(0, 997) + "..." : message;
    }

    public void markRead(Instant when) {
        if (readAt == null) {
            readAt = when;
        }
    }

    public Long getId() {
        return id;
    }

    public String getRecipient() {
        return recipient;
    }

    public Long getCaseId() {
        return caseId;
    }

    public String getCaseNumber() {
        return caseNumber;
    }

    public NotificationType getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public String getEventId() {
        return eventId;
    }

    public Instant getReadAt() {
        return readAt;
    }
}
