package com.bprr.casemanagement.notifications;

import com.bprr.casemanagement.notifications.application.EmailDeliveryService;
import com.bprr.casemanagement.notifications.infrastructure.EmailSender;
import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Email delivery with a fake mail server that can be told to fail. Runs in its own Spring context. */
@TestPropertySource(properties = {
        "app.notifications.email-enabled=true",
        "app.notifications.email-user-domain=example.org",
        "app.notifications.retry.max-attempts=3"})
@Import(EmailDeliveryIntegrationTest.FakeMail.class)
class EmailDeliveryIntegrationTest extends IntegrationTest {

    record Sent(String to, String subject, String body) {
    }

    @TestConfiguration
    static class FakeMail {

        static final List<Sent> SENT = new CopyOnWriteArrayList<>();
        static final AtomicInteger FAILURES_LEFT = new AtomicInteger();

        @Bean
        @Primary
        EmailSender fakeEmailSender() {
            return new EmailSender() {
                @Override
                public boolean isAvailable() {
                    return true;
                }

                @Override
                public void send(String to, String subject, String htmlBody) {
                    if (FAILURES_LEFT.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
                        throw new IllegalStateException("SMTP server unavailable");
                    }
                    SENT.add(new Sent(to, subject, htmlBody));
                }
            };
        }
    }

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EmailDeliveryService email;

    @BeforeEach
    void reset() {
        FakeMail.SENT.clear();
        FakeMail.FAILURES_LEFT.set(0);
    }

    private String emailStatus(String recipient) {
        return jdbc.queryForObject("select status from notification_delivery_history where recipient = ? "
                + "and channel = 'EMAIL' order by id desc limit 1", String.class, recipient);
    }

    private void makeDue(String recipient) {
        jdbc.update("update notification_delivery_history set next_attempt_at = current_timestamp - interval '1' second "
                + "where recipient = ? and channel = 'EMAIL'", recipient);
    }

    @Test
    void emailsAreSentRightAfterTheChangeAsEscapedHtml() throws Exception {
        long id = createCase();
        assign(id, "xena");
        mvc.perform(patch("/api/v1/cases/{id}/status", id).with(alice()).contentType("application/json")
                .content("{\"status\":\"IN_PROGRESS\",\"comment\":\"<script>x</script>\"}")).andExpect(status().isOk());

        assertThat(FakeMail.SENT).extracting(Sent::to).containsOnly("xena@example.org");
        var statusMail = FakeMail.SENT.stream().filter(m -> m.subject().contains("IN_PROGRESS")).findFirst().orElseThrow();
        assertThat(statusMail.body()).contains("&lt;script&gt;x&lt;/script&gt;").doesNotContain("<script>")
                .contains("/api/v1/cases/" + id);
        assertThat(emailStatus("xena")).isEqualTo("SENT");
    }

    @Test
    void failedEmailsAreRetriedWithBackoffAndFinallyGivenUp() throws Exception {
        FakeMail.FAILURES_LEFT.set(1);
        long id = createCase();
        assign(id, "yuri");

        assertThat(emailStatus("yuri")).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("select last_error from notification_delivery_history where recipient = 'yuri' "
                + "and channel = 'EMAIL'", String.class)).contains("SMTP server unavailable");
        assertThat(email.deliverDue()).as("not due yet: backoff").isZero();

        makeDue("yuri");
        email.deliverDue();
        assertThat(emailStatus("yuri")).isEqualTo("SENT");
        assertThat(jdbc.queryForObject("select attempts from notification_delivery_history where recipient = 'yuri' "
                + "and channel = 'EMAIL'", Integer.class)).isEqualTo(2);

        // A mail server that stays down: 3 attempts in all, then GAVE_UP
        FakeMail.FAILURES_LEFT.set(100);
        long other = createCase();
        assign(other, "zack");
        makeDue("zack");
        email.deliverDue();
        makeDue("zack");
        email.deliverDue();
        assertThat(emailStatus("zack")).isEqualTo("GAVE_UP");

        // An administrator can try again once the server is back
        FakeMail.FAILURES_LEFT.set(0);
        long deliveryId = jdbc.queryForObject("select id from notification_delivery_history where recipient = 'zack' "
                + "and channel = 'EMAIL'", Long.class);
        mvc.perform(post("/api/v1/notification-deliveries/{id}/retry", deliveryId).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.attempts").value(4));
    }

    @Test
    void emailCanBeTurnedOffPerUser() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/v1/notifications/preferences").with(worker("abel")).contentType("application/json")
                        .content("[{\"type\":\"CASE_ASSIGNED\",\"channel\":\"EMAIL\",\"enabled\":false}]"))
                .andExpect(status().isOk());
        long id = createCase();
        assign(id, "abel");

        assertThat(FakeMail.SENT).extracting(Sent::to).doesNotContain("abel@example.org");
        assertThat(jdbc.queryForObject("select count(*) from notifications where recipient = 'abel'", Long.class))
                .isEqualTo(1);
    }
}
