package com.bprr.casemanagement.notification;

import com.bprr.casemanagement.escalation.EscalationService;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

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
    CaseRepository cases;

    @Autowired
    EscalationService escalation;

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
        var caseFile = cases.findById(caseId).orElseThrow();
        caseFile.setDueAt(Instant.now().minus(1, ChronoUnit.HOURS));
        cases.save(caseFile);

        escalation.escalateOverdueCases();
        escalation.escalateOverdueCases(); // second run must not escalate again

        mvc.perform(get("/api/v1/cases/{id}", caseId).with(alice()))
                .andExpect(jsonPath("$.overdue").value(true))
                .andExpect(jsonPath("$.escalatedAt").isNotEmpty());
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
