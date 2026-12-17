package com.bprr.casemanagement.controller;

import com.bprr.casemanagement.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CaseControllerIntegrationTest extends IntegrationTest {

    @Test
    void createsCaseWithNumberSlaAndHistory() throws Exception {
        mvc.perform(post("/api/v1/cases").with(alice()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Billing complaint","description":"Charged twice","type":"COMPLAINT","priority":"HIGH"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.caseNumber").value(matchesPattern("CASE-\\d{4}-\\d{6}")))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.dueAt").isNotEmpty())
                .andExpect(jsonPath("$.overdue").value(false))
                .andExpect(jsonPath("$.createdBy").value("alice"));
    }

    @Test
    void runsCaseThroughItsLifecycle() throws Exception {
        long id = createCase("""
                {"title":"Lost parcel","type":"CLAIM","priority":"MEDIUM"}
                """);

        mvc.perform(patch("/api/v1/cases/{id}/assignment", id).with(supervisor()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignee\":\"alice\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").value("alice"))
                .andExpect(jsonPath("$.status").value("ASSIGNED"));

        changeStatus(id, "IN_PROGRESS", 200);
        changeStatus(id, "RESOLVED", 200);
        changeStatus(id, "CLOSED", 200);

        mvc.perform(get("/api/v1/cases/{id}", id).with(alice()))
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").isNotEmpty())
                .andExpect(jsonPath("$.allowedNextStatuses", contains("REOPENED")));

        mvc.perform(get("/api/v1/cases/{id}/history", id).with(alice()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].eventType",
                        contains("CREATED", "ASSIGNED", "STATUS_CHANGED", "STATUS_CHANGED", "STATUS_CHANGED", "STATUS_CHANGED")));
    }

    @Test
    void rejectsTransitionNotAllowedByWorkflow() throws Exception {
        long id = createCase("""
                {"title":"Data request","type":"SERVICE_REQUEST","priority":"LOW"}
                """);

        mvc.perform(patch("/api/v1/cases/{id}/status", id).with(alice()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PENDING_INFO\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Invalid status transition"))
                .andExpect(jsonPath("$.currentStatus").value("NEW"));
    }

    @Test
    void rejectsAssigningAClosedCase() throws Exception {
        long id = createCase("""
                {"title":"Duplicate","type":"COMPLAINT","priority":"LOW"}
                """);
        changeStatus(id, "CLOSED", 200);

        mvc.perform(patch("/api/v1/cases/{id}/assignment", id).with(supervisor()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignee\":\"bob\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Business rule violated"));
    }

    @Test
    void validatesRequestBody() throws Exception {
        mvc.perform(post("/api/v1/cases").with(alice()).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.type").exists())
                .andExpect(jsonPath("$.errors.priority").exists());
    }

    @Test
    void returns404ForUnknownCase() throws Exception {
        mvc.perform(get("/api/v1/cases/{id}", 999_999).with(alice()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource not found"));
    }

    @Test
    void updatingPriorityRecalculatesDueDate() throws Exception {
        long id = createCase("""
                {"title":"Fraud alert","type":"INVESTIGATION","priority":"LOW"}
                """);
        var before = JsonPath.read(mvc.perform(get("/api/v1/cases/{id}", id).with(alice())).andReturn()
                .getResponse().getContentAsString(), "$.dueAt");

        mvc.perform(put("/api/v1/cases/{id}", id).with(alice()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Fraud alert","type":"INVESTIGATION","priority":"CRITICAL"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.dueAt").value(org.hamcrest.Matchers.not(before)));
    }

    @Test
    void searchesByStatusAndText() throws Exception {
        long id = createCase("""
                {"title":"Unique-search-term invoice","type":"COMPLAINT","priority":"HIGH","assignee":"carol"}
                """);

        mvc.perform(get("/api/v1/cases").with(alice()).param("q", "unique-search-term").param("status", "ASSIGNED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(id))
                .andExpect(jsonPath("$.content[0].assignee").value("carol"));
    }

    @Test
    void addsAndListsNotes() throws Exception {
        long id = createCase("""
                {"title":"Noisy neighbour","type":"COMPLAINT","priority":"MEDIUM"}
                """);

        mvc.perform(post("/api/v1/cases/{id}/notes", id).with(alice()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Called the customer\",\"internal\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.internal").value(true));

        mvc.perform(get("/api/v1/cases/{id}/notes", id).with(alice()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].text").value("Called the customer"));
    }
}
