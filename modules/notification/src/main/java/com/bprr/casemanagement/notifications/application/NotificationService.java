package com.bprr.casemanagement.notifications.application;

import com.bprr.casemanagement.notifications.application.NotificationViews.NotificationView;
import com.bprr.casemanagement.notifications.domain.Notification;
import com.bprr.casemanagement.notifications.infrastructure.NotificationRepository;
import com.bprr.casemanagement.shared.CurrentUser;
import com.bprr.casemanagement.shared.PageResponse;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/** The logged-in user's in-app notifications. Nobody sees anyone else's. */
@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notifications;
    private final CurrentUser currentUser;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, CurrentUser currentUser, Clock clock) {
        this.notifications = notifications;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationView> mine(boolean unreadOnly, Pageable pageable) {
        String me = currentUser.username();
        var page = unreadOnly
                ? notifications.findByRecipientAndReadAtIsNull(me, pageable)
                : notifications.findByRecipient(me, pageable);
        return PageResponse.of(page, NotificationService::toView);
    }

    @Transactional(readOnly = true)
    public NotificationView get(Long id) {
        return toView(require(id));
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notifications.countByRecipientAndReadAtIsNull(currentUser.username());
    }

    public NotificationView markRead(Long id) {
        var notification = require(id);
        notification.markRead(Instant.now(clock));
        return toView(notification);
    }

    public int markAllRead() {
        return notifications.markAllRead(currentUser.username(), Instant.now(clock));
    }

    private Notification require(Long id) {
        return notifications.findByIdAndRecipient(id, currentUser.username())
                .orElseThrow(() -> new ResourceNotFoundException("Notification", id));
    }

    private static NotificationView toView(Notification n) {
        return new NotificationView(n.getId(), n.getType(), n.getCaseId(), n.getCaseNumber(), n.getMessage(),
                n.getReadAt() != null, n.getReadAt(), n.getCreatedAt());
    }
}
