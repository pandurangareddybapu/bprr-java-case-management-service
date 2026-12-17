package com.bprr.casemanagement.notifications.application;

import com.bprr.casemanagement.notifications.application.NotificationViews.DeliveryView;
import com.bprr.casemanagement.notifications.application.NotificationViews.SaveTemplate;
import com.bprr.casemanagement.notifications.application.NotificationViews.SaveTrigger;
import com.bprr.casemanagement.notifications.application.NotificationViews.TemplateView;
import com.bprr.casemanagement.notifications.application.NotificationViews.TriggerView;
import com.bprr.casemanagement.notifications.domain.DeliveryStatus;
import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.domain.NotificationDelivery;
import com.bprr.casemanagement.notifications.domain.NotificationTemplate;
import com.bprr.casemanagement.notifications.domain.NotificationTrigger;
import com.bprr.casemanagement.notifications.domain.NotificationType;
import com.bprr.casemanagement.notifications.infrastructure.NotificationDeliveryRepository;
import com.bprr.casemanagement.notifications.infrastructure.NotificationTemplateRepository;
import com.bprr.casemanagement.notifications.infrastructure.NotificationTriggerRepository;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.PageResponse;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Templates, triggers and the delivery history, for administrators. */
@Service
@Transactional
public class NotificationAdminService {

    private final NotificationTemplateRepository templates;
    private final NotificationTriggerRepository triggers;
    private final NotificationDeliveryRepository deliveries;
    private final EmailDeliveryService email;
    private final Clock clock;

    public NotificationAdminService(NotificationTemplateRepository templates, NotificationTriggerRepository triggers,
                                    NotificationDeliveryRepository deliveries, EmailDeliveryService email,
                                    Clock clock) {
        this.templates = templates;
        this.triggers = triggers;
        this.deliveries = deliveries;
        this.email = email;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<TemplateView> templates() {
        return templates.findAllByOrderByTypeAscChannelAscLanguageAsc().stream()
                .map(NotificationAdminService::toView).toList();
    }

    /** Creates or replaces the template for a type, channel and language. */
    public TemplateView saveTemplate(NotificationType type, NotificationChannel channel, String language,
                                     SaveTemplate command) {
        String lang = language.trim().toLowerCase(Locale.ROOT);
        if (!lang.matches("[a-z]{2}(-[a-z]{2})?")) {
            throw new BusinessRuleException("Language must look like 'en' or 'en-gb'.");
        }
        if (channel == NotificationChannel.EMAIL && (command.subject() == null || command.subject().isBlank())) {
            throw new BusinessRuleException("Email templates need a subject.");
        }
        var template = templates.findByTypeAndChannelAndLanguage(type, channel, lang)
                .orElseGet(() -> templates.save(new NotificationTemplate(type, channel, lang, null, command.body())));
        template.setSubject(command.subject());
        template.setBody(command.body());
        return toView(templates.saveAndFlush(template));
    }

    @Transactional(readOnly = true)
    public List<TriggerView> triggers() {
        return triggers.findAllByOrderByTypeAsc().stream().map(NotificationAdminService::toView).toList();
    }

    public TriggerView saveTrigger(NotificationType type, SaveTrigger command) {
        var trigger = triggers.findByType(type).orElseGet(() ->
                triggers.save(new NotificationTrigger(type, false, Set.of(), List.of())));
        trigger.setEnabled(command.enabled());
        trigger.setRules(command.recipients());
        trigger.setExtraUserList(command.extraUsers());
        return toView(trigger);
    }

    @Transactional(readOnly = true)
    public PageResponse<DeliveryView> deliveries(DeliveryStatus status, NotificationChannel channel, String recipient,
                                                 Long caseId, Pageable pageable) {
        return PageResponse.of(deliveries.search(status, channel, recipient, caseId, pageable),
                NotificationAdminService::toView);
    }

    /** Tries a failed or abandoned email again now. */
    public DeliveryView retry(Long id) {
        var delivery = deliveries.findById(id).orElseThrow(() -> new ResourceNotFoundException("Delivery", id));
        if (delivery.getChannel() != NotificationChannel.EMAIL || delivery.getStatus() == DeliveryStatus.SENT) {
            throw new BusinessRuleException("Only emails that were not sent can be retried.");
        }
        delivery.resetForRetry(Instant.now(clock));
        deliveries.saveAndFlush(delivery);
        return toView(delivery);
    }

    @Transactional(readOnly = true)
    public DeliveryView delivery(Long id) {
        return toView(deliveries.findById(id).orElseThrow(() -> new ResourceNotFoundException("Delivery", id)));
    }

    /** Runs after {@link #retry} commits, from the controller. */
    public void attemptNow(Long id) {
        email.deliver(id);
    }

    private static TemplateView toView(NotificationTemplate t) {
        return new TemplateView(t.getId(), t.getType(), t.getChannel(), t.getLanguage(), t.getSubject(), t.getBody(),
                t.getUpdatedAt(), t.getUpdatedBy());
    }

    private static TriggerView toView(NotificationTrigger t) {
        return new TriggerView(t.getType(), t.isEnabled(), t.rules(), t.extraUserList());
    }

    static DeliveryView toView(NotificationDelivery d) {
        return new DeliveryView(d.getId(), d.getEventId(), d.getType(), d.getRecipient(), d.getChannel(), d.getCaseId(),
                d.getCaseNumber(), d.getSubject(), d.getStatus(), d.getAttempts(), d.getLastError(),
                d.getNextAttemptAt(), d.getSentAt(), d.getCreatedAt());
    }
}
