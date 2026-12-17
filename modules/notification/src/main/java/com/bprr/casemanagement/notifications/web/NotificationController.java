package com.bprr.casemanagement.notifications.web;

import com.bprr.casemanagement.notifications.application.NotificationPreferenceService;
import com.bprr.casemanagement.notifications.application.NotificationService;
import com.bprr.casemanagement.notifications.application.NotificationViews.NotificationView;
import com.bprr.casemanagement.notifications.application.NotificationViews.PreferenceView;
import com.bprr.casemanagement.notifications.application.NotificationViews.SavePreference;
import com.bprr.casemanagement.shared.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "In-app notifications and preferences of the logged-in user")
class NotificationController {

    private final NotificationService notifications;
    private final NotificationPreferenceService preferences;

    NotificationController(NotificationService notifications, NotificationPreferenceService preferences) {
        this.notifications = notifications;
        this.preferences = preferences;
    }

    @GetMapping
    @Operation(summary = "My notifications, newest first")
    PageResponse<NotificationView> mine(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return notifications.mine(unreadOnly, pageable);
    }

    @GetMapping("/{id:\\d+}")
    @Operation(summary = "One of my notifications")
    NotificationView get(@PathVariable Long id) {
        return notifications.get(id);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "How many of my notifications are unread")
    Map<String, Long> unreadCount() {
        return Map.of("unread", notifications.unreadCount());
    }

    @PutMapping("/{id:\\d+}/read")
    @Operation(summary = "Mark one of my notifications as read")
    NotificationView markRead(@PathVariable Long id) {
        return notifications.markRead(id);
    }

    @PatchMapping("/{id:\\d+}/read")
    @Operation(summary = "Same as PUT /{id}/read (kept for existing clients)", deprecated = true)
    NotificationView markReadLegacy(@PathVariable Long id) {
        return markRead(id);
    }

    @PutMapping("/read-all")
    @Operation(summary = "Mark all my notifications as read")
    Map<String, Integer> markAllRead() {
        return Map.of("updated", notifications.markAllRead());
    }

    @PostMapping("/read-all")
    @Operation(summary = "Same as PUT /read-all (kept for existing clients)", deprecated = true)
    Map<String, Integer> markAllReadLegacy() {
        return markAllRead();
    }

    @GetMapping("/preferences")
    @Operation(summary = "Which notification types I receive, per channel (everything is on by default)")
    List<PreferenceView> preferences() {
        return preferences.mine();
    }

    @PutMapping("/preferences")
    @Operation(summary = "Turn notification types on or off per channel; types left out keep their setting")
    List<PreferenceView> updatePreferences(@RequestBody List<@Valid SavePreference> changes) {
        return preferences.update(changes);
    }
}
