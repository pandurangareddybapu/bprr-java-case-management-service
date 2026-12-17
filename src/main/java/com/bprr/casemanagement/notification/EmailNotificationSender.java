package com.bprr.casemanagement.notification;

import com.bprr.casemanagement.domain.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Sends a notification by email in the background, if email is enabled and a mail server is configured. */
@Component
public class EmailNotificationSender {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationSender.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final NotificationProperties properties;

    public EmailNotificationSender(ObjectProvider<JavaMailSender> mailSender, NotificationProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    public boolean isEnabled() {
        return properties.emailEnabled() && mailSender.getIfAvailable() != null;
    }

    @Async
    public void send(Notification notification) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!properties.emailEnabled() || sender == null) {
            return;
        }
        var message = new SimpleMailMessage();
        message.setFrom(properties.emailFrom());
        message.setTo(emailOf(notification.getRecipient()));
        message.setSubject("[%s] %s".formatted(
                notification.getCaseNumber() != null ? notification.getCaseNumber() : "Case management",
                notification.getType().name().replace('_', ' ').toLowerCase()));
        message.setText(notification.getMessage());
        try {
            sender.send(message);
        } catch (MailException e) {
            // The in-app notification is already saved; a failed email must not break anything.
            log.warn("Could not email notification {} to {}", notification.getId(), notification.getRecipient(), e);
        }
    }

    private String emailOf(String username) {
        return username.contains("@") ? username : username + "@" + properties.emailUserDomain();
    }
}
