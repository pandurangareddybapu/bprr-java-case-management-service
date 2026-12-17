package com.bprr.casemanagement.sla;

import com.bprr.casemanagement.sla.application.SlaMonitorService;
import com.bprr.casemanagement.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SlaIntegrationTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SlaMonitorService monitor;

    private static RequestPostProcessor admin() {
        return user("admin").roles("ADMIN");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String caseJson(long id) throws Exception {
        return mvc.perform(get("/api/v1/cases/{id}", id).with(viewer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static Instant instant(String json, String path) {
        return Instant.parse(JsonPath.read(json, path));
    }

    /** Moves a clock's deadline so that {@code percentUsed} of its target is used now. */
    private void useUp(long caseId, String kind, int percentUsed) {
        long targetSeconds = jdbc.queryForObject(
                "select target_minutes from sla_tracking where case_id = ? and sla_kind = ?", Long.class, caseId, kind) * 60;
        Instant deadline = Instant.now().plusSeconds(targetSeconds * (100 - percentUsed) / 100);
        jdbc.update("update sla_tracking set deadline = ? where case_id = ? and sla_kind = ?",
                Timestamp.from(deadline), caseId, kind);
    }

    @Test
    void newCasesGetResponseAndResolutionClocksFromTheirPriority() throws Exception {
        long id = createCase("{\"title\":\"SLA\",\"type\":\"CLAIM\",\"priority\":\"HIGH\"}");

        String json = caseJson(id);
        assertThat((String) JsonPath.read(json, "$.sla.policyName")).isEqualTo("High priority");
        assertThat((Integer) JsonPath.read(json, "$.sla.resolution.targetMinutes")).isEqualTo(4320);
        assertThat((Integer) JsonPath.read(json, "$.sla.response.targetMinutes")).isEqualTo(240);
        assertThat(instant(json, "$.sla.resolution.deadline"))
                .isEqualTo(instant(json, "$.createdAt").plus(Duration.ofDays(3)))
                .isEqualTo(instant(json, "$.dueAt"));

        mvc.perform(get("/api/v1/sla/cases/{id}", id).with(viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolution.state").value("RUNNING"))
                .andExpect(jsonPath("$.calendarName").value("24x7"));
    }

    @Test
    void pendingPausesTheClocksAndWorkingOnTheCaseMeetsTheResponseSla() throws Exception {
        long id = createCase();
        assign(id, "alice");
        Instant originalDeadline = instant(caseJson(id), "$.sla.resolution.deadline");

        changeStatus(id, "IN_PROGRESS", 200);
        mvc.perform(get("/api/v1/cases/{id}", id).with(viewer()))
                .andExpect(jsonPath("$.sla.response.state").value("MET"));

        changeStatus(id, "PENDING", 200);
        String paused = caseJson(id);
        assertThat((String) JsonPath.read(paused, "$.sla.resolution.state")).isEqualTo("PAUSED");
        assertThat((Object) JsonPath.read(paused, "$.dueAt")).isNull();
        mvc.perform(get("/api/v1/cases").param("overdue", "true").with(viewer()))
                .andExpect(jsonPath("$.content[*].id", org.hamcrest.Matchers.not(hasItem((int) id))));

        changeStatus(id, "IN_PROGRESS", 200);
        String resumed = caseJson(id);
        assertThat((String) JsonPath.read(resumed, "$.sla.resolution.state")).isEqualTo("RUNNING");
        assertThat(instant(resumed, "$.dueAt")).isAfterOrEqualTo(originalDeadline);
    }

    @Test
    void approachingDeadlinesWarnTheAssigneeWithoutEscalating() throws Exception {
        long id = createCase();
        assign(id, "ivy");
        useUp(id, "RESOLUTION", 85);

        monitor.runOnce();

        mvc.perform(get("/api/v1/cases/{id}", id).with(viewer()))
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.sla.resolution.escalationLevel").value(1));
        mvc.perform(get("/api/v1/notifications").with(worker("ivy")))
                .andExpect(jsonPath("$.content[*].type", hasItem("SLA_APPROACHING")));
        mvc.perform(get("/api/v1/sla/escalations").param("caseId", String.valueOf(id)).with(supervisor()))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].level").value(1));
    }

    @Test
    void aMissedResponseIsRecordedButDoesNotEscalateTheCase() throws Exception {
        long id = createCase();
        assign(id, "jack");
        useUp(id, "RESPONSE", 110);

        monitor.runOnce();

        mvc.perform(get("/api/v1/cases/{id}", id).with(viewer()))
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.sla.response.state").value("BREACHED"));
        mvc.perform(get("/api/v1/sla/breaches").param("caseId", String.valueOf(id)).with(supervisor()))
                .andExpect(jsonPath("$.content[*].kind", hasItem("RESPONSE")));
        mvc.perform(get("/api/v1/notifications").with(worker("jack")))
                .andExpect(jsonPath("$.content[*].type", hasItem("SLA_BREACHED")));
    }

    @Test
    void changingThePriorityRecomputesTheDeadlineFromTheStart() throws Exception {
        long id = createCase("{\"title\":\"Slow\",\"type\":\"CLAIM\",\"priority\":\"LOW\"}");

        mvc.perform(json(put("/api/v1/cases/{id}", id).with(alice()),
                        "{\"title\":\"Slow\",\"type\":\"CLAIM\",\"priority\":\"CRITICAL\"}"))
                .andExpect(status().isOk());

        String json = caseJson(id);
        assertThat((String) JsonPath.read(json, "$.sla.policyName")).isEqualTo("Critical priority");
        assertThat(instant(json, "$.dueAt")).isEqualTo(instant(json, "$.createdAt").plus(Duration.ofHours(24)));
    }

    @Test
    void reopeningStartsTheResolutionClockAgain() throws Exception {
        long id = createCase();
        assign(id, "alice");
        changeStatus(id, "RESOLVED", 200);
        String resolved = caseJson(id);
        assertThat((String) JsonPath.read(resolved, "$.sla.resolution.state")).isEqualTo("MET");

        changeStatus(id, "REOPENED", 200);

        String reopened = caseJson(id);
        assertThat((String) JsonPath.read(reopened, "$.sla.resolution.state")).isEqualTo("RUNNING");
        assertThat(instant(reopened, "$.sla.resolution.startedAt"))
                .isAfter(instant(resolved, "$.sla.resolution.startedAt"));
    }

    @Test
    void aMoreSpecificPolicyWithABusinessCalendarWins() throws Exception {
        String category = "S_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        mvc.perform(json(post("/api/v1/case-categories").with(admin()),
                "{\"code\":\"%s\",\"name\":\"SLA test\"}".formatted(category))).andExpect(status().isCreated());
        String calendar = mvc.perform(json(post("/api/v1/sla/calendars").with(admin()), """
                        {"name":"Office %s","timeZone":"Europe/London","twentyFourSeven":false,
                         "hours":{"MONDAY":{"start":"09:00","end":"17:00"},"FRIDAY":{"start":"09:00","end":"13:00"}},
                         "holidays":[{"date":"2026-12-25","name":"Christmas"}]}
                        """.formatted(category)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hours.MONDAY.start").value("09:00:00"))
                .andReturn().getResponse().getContentAsString();
        long calendarId = idOf(calendar);
        String policy = mvc.perform(json(post("/api/v1/sla/policies").with(admin()), """
                        {"name":"Policy %s","category":"%s","priority":"HIGH","resolutionMinutes":480,"calendarId":%d,
                         "pauseStatuses":["PENDING"],
                         "levels":[{"kind":"RESOLUTION","level":1,"thresholdPercent":100,"escalateCase":true,
                                    "notifyUsers":["sam"]}]}
                        """.formatted(category, category, calendarId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        long id = createCase("{\"title\":\"Office\",\"type\":\"CLAIM\",\"priority\":\"HIGH\",\"category\":\"%s\"}"
                .formatted(category));

        mvc.perform(get("/api/v1/sla/cases/{id}", id).with(viewer()))
                .andExpect(jsonPath("$.policyName").value("Policy " + category))
                .andExpect(jsonPath("$.calendarName").value("Office " + category))
                .andExpect(jsonPath("$.response").doesNotExist())
                .andExpect(jsonPath("$.resolution.targetMinutes").value(480));

        // The policy is in use now: it can be deactivated but not deleted
        mvc.perform(delete("/api/v1/sla/policies/{id}", idOf(policy)).with(admin()))
                .andExpect(status().isConflict());
    }

    @Test
    void policiesAndCalendarsAreValidatedAndOnlyAdminsChangeThem() throws Exception {
        String body = """
                {"name":"Bad %s","resolutionMinutes":60,"calendarId":1,
                 "levels":[{"kind":"RESOLUTION","level":1,"thresholdPercent":100},
                           {"kind":"RESOLUTION","level":2,"thresholdPercent":90}]}
                """.formatted(UUID.randomUUID());
        mvc.perform(json(post("/api/v1/sla/policies").with(supervisor()), body)).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/v1/sla/policies").with(admin()), body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("higher threshold")));
        mvc.perform(json(post("/api/v1/sla/policies").with(admin()), """
                        {"name":"No response %s","resolutionMinutes":60,"calendarId":1,
                         "levels":[{"kind":"RESPONSE","level":1,"thresholdPercent":100}]}
                        """.formatted(UUID.randomUUID())))
                .andExpect(status().isConflict());
        mvc.perform(json(post("/api/v1/sla/calendars").with(admin()),
                        "{\"name\":\"Mars\",\"timeZone\":\"Mars/Olympus\",\"twentyFourSeven\":true}"))
                .andExpect(status().isConflict());
        mvc.perform(json(post("/api/v1/sla/calendars").with(admin()),
                        "{\"name\":\"Never open\",\"timeZone\":\"UTC\",\"twentyFourSeven\":false}"))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/v1/sla/policies").with(viewer())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/sla/policies").with(supervisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Medium priority")));
    }

    @Test
    void dashboardAndMonitoringRunsAreVisibleToSupervisors() throws Exception {
        mvc.perform(post("/api/v1/sla/monitoring-runs").with(supervisor())).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/sla/monitoring-runs").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.failures").value(0));

        mvc.perform(get("/api/v1/sla/dashboard").param("days", "7").with(supervisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kinds[*].kind", hasItem("RESOLUTION")))
                .andExpect(jsonPath("$.lastRun.status").value("SUCCEEDED"));
        mvc.perform(get("/api/v1/sla/monitoring-runs").with(supervisor()))
                .andExpect(jsonPath("$.content[0].finishedAt").isNotEmpty());
        mvc.perform(get("/api/v1/sla/dashboard").with(viewer())).andExpect(status().isForbidden());
    }
}
