package com.bprr.casemanagement.notifications.web;

import com.bprr.casemanagement.notifications.application.NotificationAdminService;
import com.bprr.casemanagement.notifications.application.NotificationViews.DeliveryView;
import com.bprr.casemanagement.notifications.application.NotificationViews.SaveTemplate;
import com.bprr.casemanagement.notifications.application.NotificationViews.SaveTrigger;
import com.bprr.casemanagement.notifications.application.NotificationViews.TemplateView;
import com.bprr.casemanagement.notifications.application.NotificationViews.TriggerView;
import com.bprr.casemanagement.notifications.domain.DeliveryStatus;
import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.domain.NotificationType;
import com.bprr.casemanagement.shared.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Notification set-up and delivery history, for supervisors (read) and administrators (change). */
@RestController
@Tag(name = "Notification administration", description = "Templates, triggers and delivery history")
class NotificationAdminController {

    private final NotificationAdminService admin;

    NotificationAdminController(NotificationAdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/api/v1/notification-templates")
    @Operation(summary = "All notification templates")
    List<TemplateView> templates() {
        return admin.templates();
    }

    @PutMapping("/api/v1/notification-templates/{type}/{channel}/{language}")
    @Operation(summary = "Create or replace a template (admin). Placeholders: {{caseNumber}}, {{actor}}, "
            + "{{assignee}}, {{caseUrl}} and the event's own values; email bodies are HTML")
    TemplateView saveTemplate(@PathVariable NotificationType type, @PathVariable NotificationChannel channel,
                              @PathVariable String language, @Valid @RequestBody SaveTemplate request) {
        return admin.saveTemplate(type, channel, language, request);
    }

    @GetMapping("/api/v1/notification-triggers")
    @Operation(summary = "Which notification types are sent, and to whom")
    List<TriggerView> triggers() {
        return admin.triggers();
    }

    @PutMapping("/api/v1/notification-triggers/{type}")
    @Operation(summary = "Turn a notification type on or off and choose its recipients (admin)")
    TriggerView saveTrigger(@PathVariable NotificationType type, @Valid @RequestBody SaveTrigger request) {
        return admin.saveTrigger(type, request);
    }

    @GetMapping("/api/v1/notification-deliveries")
    @Operation(summary = "Delivery history, newest first")
    PageResponse<DeliveryView> deliveries(@RequestParam(required = false) DeliveryStatus status,
                                          @RequestParam(required = false) NotificationChannel channel,
                                          @RequestParam(required = false) String recipient,
                                          @RequestParam(required = false) Long caseId,
                                          @PageableDefault(size = 20, sort = "createdAt",
                                                  direction = Sort.Direction.DESC) Pageable pageable) {
        return admin.deliveries(status, channel, recipient, caseId, pageable);
    }

    @PostMapping("/api/v1/notification-deliveries/{id}/retry")
    @Operation(summary = "Send a failed or abandoned email again now (admin)")
    DeliveryView retry(@PathVariable Long id) {
        admin.retry(id);
        admin.attemptNow(id);
        return admin.delivery(id);
    }
}
