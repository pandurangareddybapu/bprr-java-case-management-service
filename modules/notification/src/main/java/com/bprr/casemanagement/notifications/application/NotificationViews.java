package com.bprr.casemanagement.notifications.application;

import com.bprr.casemanagement.notifications.domain.DeliveryStatus;
import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.domain.NotificationType;
import com.bprr.casemanagement.notifications.domain.RecipientRule;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Request and response bodies of the notification API. */
public final class NotificationViews {

    private NotificationViews() {
    }

    public record NotificationView(Long id, NotificationType type, Long caseId, String caseNumber, String message,
                                   boolean read, Instant readAt, Instant createdAt) {
    }

    public record PreferenceView(NotificationType type, NotificationChannel channel, boolean enabled) {
    }

    public record SavePreference(@NotNull NotificationType type, @NotNull NotificationChannel channel,
                                 @NotNull Boolean enabled) {
    }

    public record TemplateView(Long id, NotificationType type, NotificationChannel channel, String language,
                               String subject, String body, Instant updatedAt, String updatedBy) {
    }

    public record SaveTemplate(@Size(max = 200) String subject, @NotBlank @Size(max = 4000) String body) {
    }

    public record TriggerView(NotificationType type, boolean enabled, Set<RecipientRule> recipients,
                              List<String> extraUsers) {
    }

    public record SaveTrigger(@NotNull Boolean enabled, Set<RecipientRule> recipients,
                              List<@Size(max = 100) String> extraUsers) {
    }

    public record DeliveryView(Long id, String eventId, NotificationType type, String recipient,
                               NotificationChannel channel, Long caseId, String caseNumber, String subject,
                               DeliveryStatus status, int attempts, String lastError, Instant nextAttemptAt,
                               Instant sentAt, Instant createdAt) {
    }
}
