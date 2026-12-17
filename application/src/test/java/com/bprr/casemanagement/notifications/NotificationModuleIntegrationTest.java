package com.bprr.casemanagement.notifications;

import com.bprr.casemanagement.cases.api.events.CaseAssignedEvent;
import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationModuleIntegrationTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    FailedEventPublications failedPublications;

    @Autowired
    org.springframework.context.ApplicationContext context;

    @Test
    void theNotificationPoolDoesNotReplaceBootsDefaultExecutor() {
        assertThat(context.containsBean("notificationExecutor")).isTrue();
        assertThat(context.containsBean("applicationTaskExecutor")).isTrue();
    }

    private static RequestPostProcessor admin() {
        return user("admin").roles("ADMIN");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private long notificationsOf(String user, String type) {
        return jdbc.queryForObject("select count(*) from notifications where recipient = ? and type = ?",
                Long.class, user, type);
    }

    @Test
    void reassignmentTellsTheNewAndThePreviousAssignee() throws Exception {
        long id = createCase();
        assign(id, "olga");
        mvc.perform(json(post("/api/v1/cases/{id}/reassign", id).with(supervisor()),
                "{\"assignee\":\"pete\",\"reason\":\"workload\"}")).andExpect(status().isOk());

        mvc.perform(get("/api/v1/notifications").with(worker("pete")))
                .andExpect(jsonPath("$.content[0].type").value("CASE_REASSIGNED"))
                .andExpect(jsonPath("$.content[0].message", containsString("workload")));
        mvc.perform(get("/api/v1/notifications").with(worker("olga")))
                .andExpect(jsonPath("$.content[*].type", hasItem("CASE_REASSIGNED")));
    }

    @Test
    void usersCanTurnNotificationTypesOff() throws Exception {
        mvc.perform(get("/api/v1/notifications/preferences").with(worker("quinn")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(22)))
                .andExpect(jsonPath("$[?(@.type == 'STATUS_CHANGED' && @.channel == 'IN_APP')].enabled", hasItem(true)));
        mvc.perform(json(put("/api/v1/notifications/preferences").with(worker("quinn")),
                        "[{\"type\":\"STATUS_CHANGED\",\"channel\":\"IN_APP\",\"enabled\":false}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.type == 'STATUS_CHANGED' && @.channel == 'IN_APP')].enabled", hasItem(false)));

        long id = createCase();
        assign(id, "quinn");
        changeStatus(id, "IN_PROGRESS", 200); // by alice

        assertThat(notificationsOf("quinn", "CASE_ASSIGNED")).isEqualTo(1);
        assertThat(notificationsOf("quinn", "STATUS_CHANGED")).isZero();
    }

    @Test
    void triggersDecideWhoHearsAboutWhat() throws Exception {
        mvc.perform(get("/api/v1/notification-triggers").with(supervisor()))
                .andExpect(jsonPath("$[?(@.type == 'CASE_CREATED')].enabled", hasItem(false)));
        mvc.perform(json(put("/api/v1/notification-triggers/CASE_RESOLVED").with(supervisor()),
                "{\"enabled\":true}")).andExpect(status().isForbidden());
        try {
            mvc.perform(json(put("/api/v1/notification-triggers/CASE_RESOLVED").with(admin()),
                            "{\"enabled\":true,\"recipients\":[\"ASSIGNEE\"],\"extraUsers\":[\"rita\"]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.extraUsers[0]").value("rita"));

            long id = createCase();
            assign(id, "alice");
            changeStatus(id, "RESOLVED", 200); // by alice herself

            assertThat(notificationsOf("rita", "CASE_RESOLVED")).isEqualTo(1);
            assertThat(notificationsOf("alice", "CASE_RESOLVED")).isZero(); // nobody hears about their own action
        } finally {
            mvc.perform(json(put("/api/v1/notification-triggers/CASE_RESOLVED").with(admin()),
                    "{\"enabled\":true,\"recipients\":[\"ASSIGNEE\"]}")).andExpect(status().isOk());
        }
    }

    @Test
    void templatesCanBeChangedByAdmins() throws Exception {
        String original = jdbc.queryForObject(
                "select body from notification_templates where type = 'TASK_ASSIGNED' and channel = 'IN_APP'", String.class);
        try {
            mvc.perform(json(put("/api/v1/notification-templates/TASK_ASSIGNED/IN_APP/en").with(admin()),
                            "{\"body\":\"New task {{taskTitle}} for {{recipient}} on {{caseNumber}}\"}"))
                    .andExpect(status().isOk());
            long id = createCase();
            mvc.perform(json(post("/api/v1/cases/{id}/tasks", id).with(alice()),
                    "{\"title\":\"Call back\",\"assignee\":\"sven\"}")).andExpect(status().isCreated());

            mvc.perform(get("/api/v1/notifications").with(worker("sven")))
                    .andExpect(jsonPath("$.content[0].message", containsString("New task Call back for sven on CASE-")));
        } finally {
            jdbc.update("update notification_templates set body = ? where type = 'TASK_ASSIGNED' and channel = 'IN_APP'",
                    original);
        }
        mvc.perform(json(put("/api/v1/notification-templates/TASK_ASSIGNED/EMAIL/en").with(admin()),
                "{\"body\":\"<p>no subject</p>\"}")).andExpect(status().isConflict());
    }

    @Test
    void anEventHandledTwiceNotifiesOnce() {
        UUID eventId = UUID.randomUUID();
        var event = new CaseAssignedEvent(eventId, Instant.now(), CaseId.of(1), "CASE-DUP", "alice", "tara", null, false);

        transaction.executeWithoutResult(s -> events.publishEvent(event));
        transaction.executeWithoutResult(s -> events.publishEvent(event));

        assertThat(notificationsOf("tara", "CASE_ASSIGNED")).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from notification_delivery_history where event_id = ?",
                Long.class, eventId.toString())).isEqualTo(1);
    }

    @Test
    void aFailedListenerKeepsItsEventUntilItSucceeds() throws Exception {
        // Make the TASK_ASSIGNED listener fail: a recipient name too long for the database
        String tooLong = "u".repeat(150);
        jdbc.update("update notification_triggers set extra_users = ? where type = 'TASK_ASSIGNED'", tooLong);
        long id = createCase();
        try {
            mvc.perform(json(post("/api/v1/cases/{id}/tasks", id).with(alice()),
                    "{\"title\":\"Outbox\",\"assignee\":\"uma\"}")).andExpect(status().isCreated());

            assertThat(notificationsOf("uma", "TASK_ASSIGNED")).isZero();
            assertThat(jdbc.queryForObject("select count(*) from event_publication where completion_date is null "
                    + "and event_type like '%TaskAssignedEvent'", Long.class)).isEqualTo(1);
        } finally {
            jdbc.update("update notification_triggers set extra_users = null where type = 'TASK_ASSIGNED'");
        }

        failedPublications.resubmit(ResubmissionOptions.defaults().withMinAge(Duration.ZERO));

        assertThat(notificationsOf("uma", "TASK_ASSIGNED")).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from event_publication where event_type like '%TaskAssignedEvent'",
                Long.class)).isZero();
    }

    @Test
    void notificationsCanBeReadOneByOneAndTheNewRoutesWork() throws Exception {
        long id = createCase();
        assign(id, "vera");
        long notificationId = jdbc.queryForObject(
                "select max(id) from notifications where recipient = 'vera'", Long.class);

        mvc.perform(get("/api/v1/notifications/{id}", notificationId).with(worker("vera")))
                .andExpect(jsonPath("$.read").value(false));
        mvc.perform(get("/api/v1/notifications/{id}", notificationId).with(worker("walt")))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/notifications/{id}/read", notificationId).with(worker("vera")))
                .andExpect(jsonPath("$.read").value(true))
                .andExpect(jsonPath("$.readAt").isNotEmpty());
        mvc.perform(put("/api/v1/notifications/read-all").with(worker("vera"))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/notification-deliveries").param("recipient", "vera").with(supervisor()))
                .andExpect(jsonPath("$.content[0].status").value("SENT"))
                .andExpect(jsonPath("$.content[0].channel").value("IN_APP"));
        mvc.perform(get("/api/v1/notification-deliveries").with(viewer())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/notifications/preferences").with(viewer()))
                .andExpect(jsonPath("$[*].channel", not(hasItem("SMS"))));
    }
}
