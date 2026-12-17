package com.bprr.casemanagement.notifications;

import com.bprr.casemanagement.sla.application.SlaMonitorService;
import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationAndEscalationIntegrationTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SlaMonitorService monitor;

    @Test
    void assigneeIsNotifiedAndCanMarkAsRead() throws Exception {
        long caseId = createCase();
        assign(caseId, "frank");

        var result = mvc.perform(get("/api/v1/notifications").param("unreadOnly", "true").with(worker("frank")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("CASE_ASSIGNED"))
                .andExpect(jsonPath("$.content[0].caseId").value(caseId))
                .andReturn();
        long notificationId = ((Number) com.jayway.jsonpath.JsonPath
                .read(result.getResponse().getContentAsString(), "$.content[0].id")).longValue();

        // Someone else cannot see or mark frank's notification.
        mvc.perform(patch("/api/v1/notifications/{id}/read", notificationId).with(worker("mallory")))
                .andExpect(status().isNotFound());

        mvc.perform(patch("/api/v1/notifications/{id}/read", notificationId).with(worker("frank")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        mvc.perform(get("/api/v1/notifications/unread-count").with(worker("frank")))
                .andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void assigneeHearsAboutStatusChangesByOthersButNotTheirOwn() throws Exception {
        long caseId = createCase();
        assign(caseId, "gina");
        mvc.perform(post("/api/v1/notifications/read-all").with(worker("gina"))).andExpect(status().isOk());

        changeStatus(caseId, "IN_PROGRESS", 200); // by alice
        mvc.perform(get("/api/v1/notifications/unread-count").with(worker("gina")))
                .andExpect(jsonPath("$.unread").value(1));

        mvc.perform(patch("/api/v1/cases/{id}/status", caseId).with(worker("gina"))
                .contentType("application/json").content("{\"status\":\"PENDING\"}"));
        mvc.perform(get("/api/v1/notifications/unread-count").with(worker("gina")))
                .andExpect(jsonPath("$.unread").value(1));
    }

    @Test
    void overdueCasesAreEscalatedOnceAndSupervisorsNotified() throws Exception {
        long caseId = createCase();
        assign(caseId, "hank");
        // Pretend the resolution deadline passed an hour ago
        jdbc.update("update sla_tracking set deadline = ? where case_id = ? and sla_kind = 'RESOLUTION'",
                java.sql.Timestamp.from(Instant.now().minus(1, ChronoUnit.HOURS)), caseId);

        monitor.runOnce();
        monitor.runOnce(); // second run must not escalate again

        mvc.perform(get("/api/v1/cases/{id}", caseId).with(alice()))
                .andExpect(jsonPath("$.status").value("ESCALATED"))
                .andExpect(jsonPath("$.overdue").value(true))
                .andExpect(jsonPath("$.escalatedAt").isNotEmpty())
                .andExpect(jsonPath("$.sla.resolution.state").value("BREACHED"))
                .andExpect(jsonPath("$.sla.resolution.escalationLevel").value(2));
        mvc.perform(get("/api/v1/cases/{id}/history", caseId).with(alice()))
                .andExpect(jsonPath("$[?(@.eventType == 'ESCALATED')]",
                        org.hamcrest.Matchers.hasSize(1)));
        mvc.perform(get("/api/v1/notifications").with(worker("hank")))
                .andExpect(jsonPath("$.content[*].type", hasItem("CASE_ESCALATED")));
        // "sam" is configured in app.escalation.notify-users
        mvc.perform(get("/api/v1/notifications").with(supervisor()))
                .andExpect(jsonPath("$.content[*].caseId", hasItem((int) caseId)));
        mvc.perform(get("/api/v1/cases").param("overdue", "true").with(alice()))
                .andExpect(jsonPath("$.content[*].id", hasItem((int) caseId)));
    }
}
