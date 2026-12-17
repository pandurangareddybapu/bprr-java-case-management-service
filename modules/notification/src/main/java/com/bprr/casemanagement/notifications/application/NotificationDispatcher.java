package com.bprr.casemanagement.notifications.application;

import com.bprr.casemanagement.notifications.domain.Notification;
import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.domain.NotificationDelivery;
import com.bprr.casemanagement.notifications.domain.NotificationTemplate;
import com.bprr.casemanagement.notifications.domain.NotificationTrigger;
import com.bprr.casemanagement.notifications.domain.RecipientRule;
import com.bprr.casemanagement.notifications.domain.TemplateRenderer;
import com.bprr.casemanagement.notifications.infrastructure.EmailSender;
import com.bprr.casemanagement.notifications.infrastructure.NotificationDeliveryRepository;
import com.bprr.casemanagement.notifications.infrastructure.NotificationRepository;
import com.bprr.casemanagement.notifications.infrastructure.NotificationTemplateRepository;
import com.bprr.casemanagement.notifications.infrastructure.NotificationTriggerRepository;
import com.bprr.casemanagement.shared.CurrentUser;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Turns one event into notifications: picks the recipients from the type's trigger, drops the actor
 * (nobody hears about their own action), honours each user's preferences, renders the templates and
 * records one delivery per recipient and channel. In-app notifications are saved on the spot; emails are
 * sent right after the transaction commits, and retried later if that fails.
 * <p>
 * A delivery that already exists for the same event, recipient and channel is skipped, so handling an
 * event twice (after a resubmission) notifies nobody twice.
 */
@Component
class NotificationDispatcher {

    /** The retry job leaves new emails alone this long, so the immediate attempt goes first. */
    static final Duration FIRST_ATTEMPT_GRACE = Duration.ofMinutes(1);

    private final NotificationTriggerRepository triggers;
    private final NotificationTemplateRepository templates;
    private final NotificationRepository notifications;
    private final NotificationDeliveryRepository deliveries;
    private final NotificationPreferenceService preferences;
    private final EmailDeliveryService email;
    private final EmailSender emailSender;
    private final NotificationProperties properties;
    private final EscalationProperties escalation;
    private final MeterRegistry meters;
    private final Clock clock;

    NotificationDispatcher(NotificationTriggerRepository triggers, NotificationTemplateRepository templates,
                           NotificationRepository notifications, NotificationDeliveryRepository deliveries,
                           NotificationPreferenceService preferences, EmailDeliveryService email,
                           EmailSender emailSender, NotificationProperties properties,
                           EscalationProperties escalation, MeterRegistry meters, Clock clock) {
        this.triggers = triggers;
        this.templates = templates;
        this.notifications = notifications;
        this.deliveries = deliveries;
        this.preferences = preferences;
        this.email = email;
        this.emailSender = emailSender;
        this.properties = properties;
        this.escalation = escalation;
        this.meters = meters;
        this.clock = clock;
    }

    /** Must run inside a transaction. */
    void dispatch(NotificationRequest request) {
        var trigger = triggers.findByType(request.type()).orElse(null);
        if (trigger == null || !trigger.isEnabled()) {
            return;
        }
        Set<String> recipients = recipients(request, trigger);
        if (recipients.isEmpty()) {
            return;
        }
        Map<String, String> values = values(request);
        List<NotificationChannel> channels = emailActive()
                ? List.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL)
                : List.of(NotificationChannel.IN_APP);
        Instant now = Instant.now(clock);
        String eventId = request.eventId().toString();
        List<Long> emails = new ArrayList<>();
        for (String recipient : recipients) {
            for (NotificationChannel channel : channels) {
                if (!preferences.allows(recipient, request.type(), channel)
                        || deliveries.existsByEventIdAndRecipientAndChannel(eventId, recipient, channel)) {
                    continue;
                }
                Map<String, String> personal = new HashMap<>(values);
                personal.put("recipient", recipient);
                Rendered text = render(request, channel, personal);
                var delivery = new NotificationDelivery(eventId, request.type(), recipient, channel,
                        request.caseId(), request.caseNumber(), text.subject(), text.body());
                if (channel == NotificationChannel.IN_APP) {
                    notifications.save(new Notification(eventId, recipient, request.caseId(), request.caseNumber(),
                            request.type(), text.body()));
                    delivery.markSent(now);
                    deliveries.save(delivery);
                    count(channel, "SENT");
                } else {
                    delivery.scheduleFirstAttempt(now.plus(FIRST_ATTEMPT_GRACE));
                    emails.add(deliveries.save(delivery).getId());
                    count(channel, "PENDING");
                }
            }
        }
        if (!emails.isEmpty()) {
            afterCommit(() -> emails.forEach(email::deliver));
        }
    }

    boolean emailActive() {
        return properties.emailEnabled() && emailSender.isAvailable();
    }

    private Set<String> recipients(NotificationRequest request, NotificationTrigger trigger) {
        Set<String> result = new LinkedHashSet<>();
        for (RecipientRule rule : trigger.rules()) {
            switch (rule) {
                case ASSIGNEE -> result.add(request.assignee());
                case PREVIOUS_ASSIGNEE -> result.add(request.previousAssignee());
                case ESCALATION_CONTACTS -> result.addAll(escalation.notifyUsers());
                case LEVEL_USERS -> result.addAll(request.levelUsers() == null ? List.of() : request.levelUsers());
            }
        }
        result.addAll(trigger.extraUserList());
        result.removeIf(r -> r == null || r.isBlank() || CurrentUser.SYSTEM.equals(r)
                || Objects.equals(r, request.actor()));
        return result;
    }

    private Map<String, String> values(NotificationRequest r) {
        Map<String, String> values = new HashMap<>();
        values.put("caseNumber", r.caseNumber());
        values.put("caseId", r.caseId() == null ? "" : r.caseId().toString());
        values.put("caseUrl", r.caseId() == null ? "" : properties.baseUrl() + "/api/v1/cases/" + r.caseId());
        values.put("actor", r.actor());
        values.put("assignee", r.assignee());
        values.put("previousAssignee", r.previousAssignee());
        values.put("type", r.type().name());
        if (r.variables() != null) {
            values.putAll(r.variables());
        }
        return values;
    }

    private record Rendered(String subject, String body) {
    }

    private Rendered render(NotificationRequest request, NotificationChannel channel, Map<String, String> values) {
        var template = template(request, channel);
        boolean html = channel == NotificationChannel.EMAIL;
        if (template == null) {
            String text = "%s: %s".formatted(request.caseNumber(), request.type().name().replace('_', ' ').toLowerCase());
            return new Rendered(text, html ? "<p>" + TemplateRenderer.render("{{t}}", Map.of("t", text), true) + "</p>"
                    : text);
        }
        return new Rendered(TemplateRenderer.render(template.getSubject(), values, false),
                TemplateRenderer.render(template.getBody(), values, html));
    }

    private NotificationTemplate template(NotificationRequest request, NotificationChannel channel) {
        return templates.findByTypeAndChannelAndLanguage(request.type(), channel, properties.language())
                .or(() -> templates.findByTypeAndChannelAndLanguage(request.type(), channel, "en"))
                .orElse(null);
    }

    private void count(NotificationChannel channel, String status) {
        meters.counter("notifications.delivery", "channel", channel.name(), "status", status).increment();
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
