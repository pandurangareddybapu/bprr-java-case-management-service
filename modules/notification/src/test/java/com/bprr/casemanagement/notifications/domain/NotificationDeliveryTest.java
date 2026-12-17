package com.bprr.casemanagement.notifications.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationDeliveryTest {

    private static final Duration FIRST = Duration.ofMinutes(1);
    private static final Duration MAX = Duration.ofMinutes(10);
    private static final Instant T0 = Instant.parse("2026-12-01T00:00:00Z");

    private static NotificationDelivery email() {
        return new NotificationDelivery("e-1", NotificationType.CASE_ASSIGNED, "ann", NotificationChannel.EMAIL,
                1L, "CASE-1", "subject", "<p>body</p>");
    }

    @Test
    void backoffDoublesUpToTheMaximum() {
        assertThat(NotificationDelivery.backoff(1, FIRST, 2.0, MAX)).isEqualTo(Duration.ofMinutes(1));
        assertThat(NotificationDelivery.backoff(2, FIRST, 2.0, MAX)).isEqualTo(Duration.ofMinutes(2));
        assertThat(NotificationDelivery.backoff(4, FIRST, 2.0, MAX)).isEqualTo(Duration.ofMinutes(8));
        assertThat(NotificationDelivery.backoff(5, FIRST, 2.0, MAX)).isEqualTo(MAX);
        assertThat(NotificationDelivery.backoff(60, FIRST, 2.0, MAX)).isEqualTo(MAX);
    }

    @Test
    void failuresAreRetriedThenGivenUp() {
        var d = email();
        assertThat(d.recordFailure(T0, "smtp down", 3, FIRST, 2.0, MAX)).isEqualTo(DeliveryStatus.FAILED);
        assertThat(d.getNextAttemptAt()).isEqualTo(T0.plus(FIRST));
        assertThat(d.recordFailure(T0, "smtp down", 3, FIRST, 2.0, MAX)).isEqualTo(DeliveryStatus.FAILED);
        assertThat(d.getNextAttemptAt()).isEqualTo(T0.plus(Duration.ofMinutes(2)));
        assertThat(d.recordFailure(T0, "smtp down", 3, FIRST, 2.0, MAX)).isEqualTo(DeliveryStatus.GAVE_UP);
        assertThat(d.getNextAttemptAt()).isNull();
        assertThat(d.getAttempts()).isEqualTo(3);
        assertThat(d.isDeliverable()).isFalse();

        d.resetForRetry(T0);
        assertThat(d.isDeliverable()).isTrue();
        d.recordSuccess(T0);
        assertThat(d.getStatus()).isEqualTo(DeliveryStatus.SENT);
        assertThat(d.getLastError()).isNull();
        assertThat(d.getAttempts()).isEqualTo(4);
    }

    @Test
    void triggersKeepTheirRulesAndUsers() {
        var t = new NotificationTrigger(NotificationType.CASE_ESCALATED, true,
                Set.of(RecipientRule.ESCALATION_CONTACTS, RecipientRule.ASSIGNEE), List.of(" sam ", "", "sam", "ada"));
        assertThat(t.rules()).containsExactlyInAnyOrder(RecipientRule.ASSIGNEE, RecipientRule.ESCALATION_CONTACTS);
        assertThat(t.extraUserList()).containsExactly("sam", "ada");
        t.setRules(Set.of());
        assertThat(t.rules()).isEmpty();
    }
}
