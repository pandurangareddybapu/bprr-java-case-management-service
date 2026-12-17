package com.bprr.casemanagement.controller;

import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CaseTaskIntegrationTest extends IntegrationTest {

    private long addTask(long caseId, String json) throws Exception {
        var result = mvc.perform(post("/api/v1/cases/{id}/tasks", caseId).with(alice())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        return idOf(result.getResponse().getContentAsString());
    }

    private void updateTask(long caseId, long taskId, String json, int expected) throws Exception {
        mvc.perform(patch("/api/v1/cases/{id}/tasks/{taskId}", caseId, taskId).with(alice())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().is(expected));
    }

    @Test
    void caseCannotBeResolvedWhileTasksAreOpen() throws Exception {
        long caseId = createCase();
        long taskId = addTask(caseId, """
                {"title":"Call the customer","assignee":"alice"}
                """);

        changeStatus(caseId, "RESOLVED", 409);

        updateTask(caseId, taskId, "{\"status\":\"DONE\"}", 200);
        changeStatus(caseId, "RESOLVED", 200);

        mvc.perform(get("/api/v1/cases/{id}/tasks", caseId).with(alice()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("DONE"))
                .andExpect(jsonPath("$[0].completedAt").isNotEmpty());
    }

    @Test
    void finishedTasksCannotChange() throws Exception {
        long caseId = createCase();
        long taskId = addTask(caseId, "{\"title\":\"Obsolete\"}");
        updateTask(caseId, taskId, "{\"status\":\"CANCELLED\"}", 200);
        updateTask(caseId, taskId, "{\"status\":\"IN_PROGRESS\"}", 409);
    }

    @Test
    void myTasksListsOpenTasksAssignedToMe() throws Exception {
        long caseId = createCase();
        addTask(caseId, """
                {"title":"Unique task for erin","assignee":"erin"}
                """);

        mvc.perform(get("/api/v1/tasks/mine").with(worker("erin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem("Unique task for erin")));
    }

    @Test
    void historyRecordsTaskChanges() throws Exception {
        long caseId = createCase();
        long taskId = addTask(caseId, "{\"title\":\"Check records\"}");
        updateTask(caseId, taskId, "{\"status\":\"IN_PROGRESS\",\"assignee\":\"bob\"}", 200);

        mvc.perform(get("/api/v1/cases/{id}/history", caseId).with(alice()))
                .andExpect(jsonPath("$[*].eventType", hasItem("TASK_ADDED")))
                .andExpect(jsonPath("$[*].eventType", hasItem("TASK_UPDATED")));
    }

    @Test
    void tasksCannotBeAddedToClosedCases() throws Exception {
        long caseId = createCase();
        changeStatus(caseId, "CLOSED", 200);
        mvc.perform(post("/api/v1/cases/{id}/tasks", caseId).with(alice())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Too late\"}"))
                .andExpect(status().isConflict());
    }
}
