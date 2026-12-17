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

/**
 * The text of one notification type on one channel in one language. Uses {@code {{variable}}}
 * placeholders; the email body is HTML. Seeded defaults can be changed by an administrator.
 */
@Entity
@Table(name = "notification_templates")
public class NotificationTemplate extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private NotificationChannel channel;

    @Column(nullable = false, length = 10, updatable = false)
    private String language;

    /** Email subject; unused for in-app messages. */
    @Column(length = 200)
    private String subject;

    @Column(nullable = false, length = 4000)
    private String body;

    @Version
    private long version;

    protected NotificationTemplate() {
    }

    public NotificationTemplate(NotificationType type, NotificationChannel channel, String language, String subject,
                                String body) {
        this.type = type;
        this.channel = channel;
        this.language = language;
        this.subject = subject;
        this.body = body;
    }

    public Long getId() {
        return id;
    }

    public NotificationType getType() {
        return type;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getLanguage() {
        return language;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }
}
