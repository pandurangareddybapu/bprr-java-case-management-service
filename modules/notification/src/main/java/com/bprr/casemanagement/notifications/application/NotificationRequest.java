package com.bprr.casemanagement.notifications.application;

import com.bprr.casemanagement.notifications.domain.NotificationType;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything needed to notify people about one event, taken from the event's payload.
 *
 * @param variables extra template values on top of the common ones (caseNumber, actor, assignee…)
 */
record NotificationRequest(
        UUID eventId,
        NotificationType type,
        Long caseId,
        String caseNumber,
        String actor,
        String assignee,
        String previousAssignee,
        List<String> levelUsers,
        Map<String, String> variables) {
}
