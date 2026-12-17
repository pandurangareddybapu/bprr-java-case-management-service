package com.bprr.casemanagement.notification;

import com.bprr.casemanagement.domain.Notification;
import com.bprr.casemanagement.domain.NotificationType;
import com.bprr.casemanagement.dto.NotificationResponse;
import com.bprr.casemanagement.shared.PageResponse;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import com.bprr.casemanagement.repository.NotificationRepository;
import com.bprr.casemanagement.shared.CurrentUser;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notifications;
    private final EmailNotificationSender email;
    private final Clock clock;
    private final CurrentUser currentUser;

    public NotificationService(NotificationRepository notifications, EmailNotificationSender email, Clock clock, CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.notifications = notifications;
        this.email = email;
        this.clock = clock;
    }

    /** Saves an in-app notification and, if configured, emails it. */
    public void notify(String recipient, Long caseId, String caseNumber, NotificationType type, String message) {
        if (recipient == null || recipient.isBlank() || CurrentUser.SYSTEM.equals(recipient)) {
            return;
        }
        var saved = notifications.save(new Notification(recipient, caseId, caseNumber, type, message));
        if (email.isEnabled()) {
            email.send(saved);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> mine(boolean unreadOnly, Pageable pageable) {
        String me = currentUser.username();
        var page = unreadOnly
                ? notifications.findByRecipientAndReadAtIsNull(me, pageable)
                : notifications.findByRecipient(me, pageable);
        return PageResponse.of(page, NotificationService::toResponse);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notifications.countByRecipientAndReadAtIsNull(currentUser.username());
    }

    public NotificationResponse markRead(Long id) {
        var notification = notifications.findByIdAndRecipient(id, currentUser.username())
                .orElseThrow(() -> new ResourceNotFoundException("Notification", id));
        notification.markRead(Instant.now(clock));
        return toResponse(notification);
    }

    public int markAllRead() {
        return notifications.markAllRead(currentUser.username(), Instant.now(clock));
    }

    private static NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getCaseId(), n.getCaseNumber(), n.getMessage(),
                n.getReadAt() != null, n.getCreatedAt());
    }
}
