package com.bprr.casemanagement.notifications.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Whether a notification type is sent at all, and to whom. */
@Entity
@Table(name = "notification_triggers")
public class NotificationTrigger extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 30, updatable = false)
    private NotificationType type;

    @Column(nullable = false)
    private boolean enabled;

    /** Comma-separated {@link RecipientRule}s. */
    @Column(length = 200)
    private String recipients;

    /** Comma-separated usernames who always hear about this type. */
    @Column(name = "extra_users", length = 500)
    private String extraUsers;

    @Version
    private long version;

    protected NotificationTrigger() {
    }

    public NotificationTrigger(NotificationType type, boolean enabled, Set<RecipientRule> rules, List<String> users) {
        this.type = type;
        this.enabled = enabled;
        setRules(rules);
        setExtraUserList(users);
    }

    public Set<RecipientRule> rules() {
        if (recipients == null || recipients.isBlank()) {
            return EnumSet.noneOf(RecipientRule.class);
        }
        return Arrays.stream(recipients.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(RecipientRule::valueOf).collect(Collectors.toCollection(() -> EnumSet.noneOf(RecipientRule.class)));
    }

    public void setRules(Set<RecipientRule> rules) {
        this.recipients = rules == null || rules.isEmpty() ? null
                : rules.stream().sorted().map(Enum::name).collect(Collectors.joining(","));
    }

    public List<String> extraUserList() {
        return extraUsers == null ? List.of()
                : Arrays.stream(extraUsers.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public void setExtraUserList(List<String> users) {
        this.extraUsers = users == null || users.isEmpty() ? null
                : users.stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().collect(Collectors.joining(","));
    }

    public NotificationType getType() {
        return type;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
