package com.bprr.casemanagement.notifications.infrastructure;

/** Sends one HTML email. Throws on failure so the attempt can be recorded and retried. */
public interface EmailSender {

    /** False when no mail server is configured: email deliveries are then not created at all. */
    boolean isAvailable();

    void send(String to, String subject, String htmlBody);
}
