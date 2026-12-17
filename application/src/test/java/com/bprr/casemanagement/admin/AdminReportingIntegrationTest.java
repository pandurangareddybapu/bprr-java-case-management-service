package com.bprr.casemanagement.admin;

import com.bprr.casemanagement.sla.application.SlaMonitorService;
import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Each test works on cases of its own category, so other tests' data never changes the figures. */
class AdminReportingIntegrationTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SlaMonitorService monitor;

    private String category;


    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @BeforeEach
    void category() throws Exception {
        category = "R_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        mvc.perform(json(post("/api/v1/case-categories").with(admin()),
                "{\"code\":\"%s\",\"name\":\"Report test\"}".formatted(category))).andExpect(status().isCreated());
    }

    private long newCase(String type, String priority) throws Exception {
        return createCase("{\"title\":\"Report\",\"type\":\"%s\",\"priority\":\"%s\",\"category\":\"%s\"}"
                .formatted(type, priority, category));
    }

    @Test
    void summariesCountTheFilteredCases() throws Exception {
        long a = newCase("CLAIM", "HIGH");
        newCase("CLAIM", "LOW");
        newCase("COMPLAINT", "HIGH");
        assign(a, "alice");
        changeStatus(a, "RESOLVED", 200);

        mvc.perform(get("/api/v1/admin/cases/status-summary").param("category", category).with(supervisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.byStatus.NEW").value(2))
                .andExpect(jsonPath("$.byStatus.RESOLVED").value(1))
                .andExpect(jsonPath("$.byStatus.CLOSED").value(0));
        mvc.perform(get("/api/v1/admin/cases/priority-summary").param("category", category.toLowerCase())
                        .with(supervisor()))
                .andExpect(jsonPath("$.byPriority.HIGH").value(2))
                .andExpect(jsonPath("$.openByPriority.HIGH").value(1))
                .andExpect(jsonPath("$.bySeverity.MEDIUM").value(3));
        mvc.perform(get("/api/v1/admin/cases/breakdown").param("category", category).param("type", "CLAIM")
                        .with(supervisor()))
                .andExpect(jsonPath("$.byType.CLAIM").value(2))
                .andExpect(jsonPath("$.byType.COMPLAINT").value(0))
                .andExpect(jsonPath("$.byCategory." + category).value(2));
        mvc.perform(get("/api/v1/admin/cases/status-summary").param("category", category)
                        .param("from", Instant.now().plus(1, ChronoUnit.HOURS).toString()).with(supervisor()))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void workloadIsShownPerUserAndPerTeam() throws Exception {
        long team = idOf(mvc.perform(json(post("/api/v1/teams").with(supervisor()),
                        "{\"name\":\"Report team %s\"}".formatted(category)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        // sam supervises the team (not available for routing), so he can assign its cases
        mvc.perform(json(put("/api/v1/teams/{id}/members/sam", team).with(supervisor()),
                "{\"available\":false}")).andExpect(status().isOk());
        long first = createCase("{\"title\":\"t\",\"type\":\"CLAIM\",\"priority\":\"LOW\",\"category\":\"%s\","
                .formatted(category) + "\"teamId\":%d}".formatted(team));
        createCase("{\"title\":\"t\",\"type\":\"CLAIM\",\"priority\":\"LOW\",\"category\":\"%s\",\"teamId\":%d}"
                .formatted(category, team));
        assign(first, "rex");
        mvc.perform(json(post("/api/v1/cases/{id}/tasks", first).with(alice()),
                "{\"title\":\"Call\",\"assignee\":\"rex\"}")).andExpect(status().isCreated());

        mvc.perform(get("/api/v1/admin/users/workload").param("category", category).with(supervisor()))
                .andExpect(jsonPath("$.users", hasSize(1)))
                .andExpect(jsonPath("$.users[0].assignee").value("rex"))
                .andExpect(jsonPath("$.users[0].openCases").value(1))
                .andExpect(jsonPath("$.users[0].openTasks").value(1))
                .andExpect(jsonPath("$.unassignedOpenCases").value(1));
        mvc.perform(get("/api/v1/admin/teams/workload").param("teamId", String.valueOf(team)).with(supervisor()))
                .andExpect(jsonPath("$.teams", hasSize(1)))
                .andExpect(jsonPath("$.teams[0].teamName").value("Report team " + category))
                .andExpect(jsonPath("$.teams[0].openCases").value(2))
                .andExpect(jsonPath("$.teams[0].unassignedOpenCases").value(1));
    }

    @Test
    void caseTrendsAreGroupedByDayWeekOrMonth() throws Exception {
        long a = newCase("CLAIM", "LOW");
        newCase("CLAIM", "LOW");
        assign(a, "alice");
        changeStatus(a, "RESOLVED", 200);
        changeStatus(a, "CLOSED", 200);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        String from = today.minusDays(9).atStartOfDay(ZoneOffset.UTC).toInstant().toString();
        String to = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toString();

        mvc.perform(get("/api/v1/admin/reports/case-trends").param("category", category).param("from", from)
                        .param("to", to).with(supervisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points", hasSize(10)))
                .andExpect(jsonPath("$.points[9].periodStart").value(today.toString()))
                .andExpect(jsonPath("$.points[9].opened").value(2))
                .andExpect(jsonPath("$.points[9].resolved").value(1))
                .andExpect(jsonPath("$.points[9].closed").value(1))
                .andExpect(jsonPath("$.opened").value(2));
        mvc.perform(get("/api/v1/admin/reports/case-trends").param("category", category).param("from", from)
                        .param("to", to).param("interval", "MONTH").with(supervisor()))
                .andExpect(jsonPath("$.interval").value("MONTH"))
                .andExpect(jsonPath("$.opened").value(2));
        mvc.perform(get("/api/v1/admin/reports/case-trends").param("from", to).param("to", from).with(supervisor()))
                .andExpect(status().isConflict());
    }

    @Test
    void slaFiguresAreFilteredByCaseAttributes() throws Exception {
        long met = newCase("CLAIM", "HIGH");
        long breached = newCase("CLAIM", "HIGH");
        newCase("CLAIM", "HIGH");
        assign(met, "alice");
        changeStatus(met, "RESOLVED", 200);
        assign(breached, "alice");
        jdbc.update("update sla_tracking set deadline = ? where case_id = ? and sla_kind = 'RESOLUTION'",
                Timestamp.from(Instant.now().minus(1, ChronoUnit.HOURS)), breached);
        monitor.runOnce();

        mvc.perform(get("/api/v1/admin/sla/summary").param("category", category).with(supervisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kinds[?(@.kind == 'RESOLUTION')].met").value(hasItem(1)))
                .andExpect(jsonPath("$.kinds[?(@.kind == 'RESOLUTION')].compliancePercent").value(hasItem(100.0)))
                .andExpect(jsonPath("$.kinds[?(@.kind == 'RESOLUTION')].running").value(hasItem(1)))
                .andExpect(jsonPath("$.kinds[?(@.kind == 'RESOLUTION')].breachedOpen").value(hasItem(1)))
                .andExpect(jsonPath("$.kinds[?(@.kind == 'RESOLUTION')].breachesInPeriod").value(hasItem(1)))
                .andExpect(jsonPath("$.kinds[?(@.kind == 'RESPONSE')].met").value(hasItem(1)));
        mvc.perform(get("/api/v1/admin/reports/sla-breaches").param("category", category).param("interval", "WEEK")
                        .with(supervisor()))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/api/v1/admin/sla/summary").param("category", category).param("priority", "LOW")
                        .with(supervisor()))
                .andExpect(jsonPath("$.kinds[?(@.kind == 'RESOLUTION')].running").value(hasItem(0)));
    }

    @Test
    void theDashboardIsForSupervisorsAndAdmins() throws Exception {
        newCase("CLAIM", "CRITICAL");
        mvc.perform(get("/api/v1/admin/dashboard").param("category", category).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cases.totalCases").value(1))
                .andExpect(jsonPath("$.openByPriority.CRITICAL").value(1))
                .andExpect(jsonPath("$.sla", hasSize(2)))
                .andExpect(jsonPath("$.dueWithin24Hours[*].kind", hasItem("RESPONSE")));
        mvc.perform(get("/api/v1/admin/dashboard").with(worker("alice"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/users/workload").with(viewer())).andExpect(status().isForbidden());
    }
}
