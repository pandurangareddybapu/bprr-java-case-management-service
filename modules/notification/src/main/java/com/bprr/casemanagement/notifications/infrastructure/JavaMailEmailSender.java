package com.bprr.casemanagement.notifications.infrastructure;

import com.bprr.casemanagement.notifications.application.NotificationProperties;
import jakarta.mail.MessagingException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** {@link EmailSender} on Spring's {@link JavaMailSender} (configured by {@code spring.mail.*}). */
@Component
class JavaMailEmailSender implements EmailSender {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final NotificationProperties properties;

    JavaMailEmailSender(ObjectProvider<JavaMailSender> mailSender, NotificationProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public boolean isAvailable() {
        return mailSender.getIfAvailable() != null;
    }

    @Override
    public void send(String to, String subject, String htmlBody) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("No mail server is configured (spring.mail.host).");
        }
        var message = sender.createMimeMessage();
        try {
            var helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.emailFrom());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
        } catch (MessagingException ex) {
            throw new MailPreparationException(ex);
        }
        sender.send(message);
    }
}
