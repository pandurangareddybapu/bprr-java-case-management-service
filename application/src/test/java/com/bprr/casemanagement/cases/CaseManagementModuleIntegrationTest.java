package com.bprr.casemanagement.cases;

import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Child cases, teams and routing, reassignment, workflow rules and categories. */
class CaseManagementModuleIntegrationTest extends IntegrationTest {

    private static RequestPostProcessor admin() {
        return user("admin").roles("ADMIN");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private long createChild(long parentId) throws Exception {
        var result = mvc.perform(json(post("/api/v1/cases/{id}/children", parentId).with(alice()),
                        "{\"title\":\"Child\",\"type\":\"COMPLAINT\",\"priority\":\"LOW\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentCaseId").value(parentId))
                .andReturn();
        return idOf(result.getResponse().getContentAsString());
    }

    /** A category only this test uses, so its routing rules never catch other tests' cases. */
    private String uniqueCategory() throws Exception {
        String code = "T_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        mvc.perform(json(post("/api/v1/case-categories").with(admin()),
                        "{\"code\":\"%s\",\"name\":\"Test %s\"}".formatted(code, code)))
                .andExpect(status().isCreated());
        return code;
    }

    private long createTeam() throws Exception {
        var result = mvc.perform(json(post("/api/v1/teams").with(supervisor()),
                        "{\"name\":\"Team %s\"}".formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result.getResponse().getContentAsString());
    }

    private void putMember(long teamId, String username, String skillsJson, boolean available) throws Exception {
        mvc.perform(json(put("/api/v1/teams/{id}/members/{u}", teamId, username).with(supervisor()),
                        "{\"skills\":%s,\"available\":%s}".formatted(skillsJson, available)))
                .andExpect(status().isOk());
    }

    @Test
    void childCasesBlockClosingTheParentUntilTheyAreClosed() throws Exception {
        long parent = createCase();
        long child = createChild(parent);

        mvc.perform(get("/api/v1/cases/{id}/children", parent).with(viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains((int) child)));

        assign(parent, "alice");
        changeStatus(parent, "RESOLVED", 409);

        assign(child, "alice");
        changeStatus(child, "RESOLVED", 200);
        changeStatus(child, "CLOSED", 200);
        changeStatus(parent, "RESOLVED", 200);
    }

    @Test
    void independentChildrenDoNotBlockTheParent() throws Exception {
        mvc.perform(json(put("/api/v1/case-workflows/INVESTIGATION").with(admin()),
                        "{\"parentCompletionRule\":\"INDEPENDENT\",\"blockResolutionWithOpenTasks\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentCompletionRule").value("INDEPENDENT"));
        try {
            long parent = createCase("{\"title\":\"Inv\",\"type\":\"INVESTIGATION\",\"priority\":\"LOW\",\"assignee\":\"alice\"}");
            createChild(parent);
            changeStatus(parent, "RESOLVED", 200);
        } finally {
            mvc.perform(json(put("/api/v1/case-workflows/INVESTIGATION").with(admin()),
                            "{\"parentCompletionRule\":\"ALL_CHILDREN_CLOSED\",\"blockResolutionWithOpenTasks\":true}"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void hierarchiesCannotFormCycles() throws Exception {
        long a = createCase();
        long b = createChild(a);
        long c = createChild(b);

        mvc.perform(json(put("/api/v1/cases/{id}/parent", a).with(alice()), "{\"parentCaseId\":%d}".formatted(c)))
                .andExpect(status().isConflict());
        mvc.perform(json(put("/api/v1/cases/{id}/parent", a).with(alice()), "{\"parentCaseId\":%d}".formatted(a)))
                .andExpect(status().isConflict());

        // Moving c directly under a is fine, and detaching it works
        mvc.perform(json(put("/api/v1/cases/{id}/parent", c).with(alice()), "{\"parentCaseId\":%d}".formatted(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentCaseId").value(a));
        mvc.perform(delete("/api/v1/cases/{id}/parent", c).with(supervisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentCaseId").doesNotExist());
        mvc.perform(get("/api/v1/cases/{id}/history", a).with(viewer()))
                .andExpect(jsonPath("$[*].eventType", hasItem("CHILD_REMOVED")));
    }

    @Test
    void newCasesAreRoutedToTheLeastLoadedSkilledMember() throws Exception {
        String category = uniqueCategory();
        long team = createTeam();
        putMember(team, "router-a", "[\"fraud\"]", true);
        putMember(team, "router-b", "[\"FRAUD\"]", true);
        putMember(team, "router-c", "[\"FRAUD\"]", false);
        mvc.perform(json(post("/api/v1/routing-rules").with(admin()), """
                        {"name":"Fraud","ruleOrder":1,"category":"%s","teamId":%d,"requiredSkill":"FRAUD"}
                        """.formatted(category, team)))
                .andExpect(status().isCreated());

        String body = "{\"title\":\"Routed\",\"type\":\"CLAIM\",\"priority\":\"HIGH\",\"category\":\"%s\"}"
                .formatted(category.toLowerCase());
        long first = createCase(body);
        long second = createCase(body);

        mvc.perform(get("/api/v1/cases/{id}", first).with(viewer()))
                .andExpect(jsonPath("$.assignee").value("router-a"))
                .andExpect(jsonPath("$.teamId").value(team))
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.category").value(category));
        mvc.perform(get("/api/v1/cases/{id}", second).with(viewer()))
                .andExpect(jsonPath("$.assignee").value("router-b"));
        mvc.perform(get("/api/v1/cases/{id}/assignments", first).with(viewer()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("AUTOMATIC"));
        mvc.perform(get("/api/v1/cases").param("teamId", String.valueOf(team)).with(viewer()))
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void reassignmentNeedsAReasonAndASupervisor() throws Exception {
        long caseId = createCase();
        assign(caseId, "alice");

        mvc.perform(json(post("/api/v1/cases/{id}/reassign", caseId).with(supervisor()), "{\"assignee\":\"bob\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/v1/cases/{id}/reassign", caseId).with(alice()),
                        "{\"assignee\":\"bob\",\"reason\":\"holiday\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/v1/cases/{id}/assign", caseId).with(supervisor()), "{\"assignee\":\"bob\"}"))
                .andExpect(status().isConflict());

        mvc.perform(json(post("/api/v1/cases/{id}/reassign", caseId).with(supervisor()),
                        "{\"assignee\":\"bob\",\"reason\":\"holiday\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").value("bob"));
        mvc.perform(get("/api/v1/cases/{id}/assignments", caseId).with(viewer()))
                .andExpect(jsonPath("$[*].type", contains("MANUAL", "REASSIGNMENT")))
                .andExpect(jsonPath("$[1].reason").value("holiday"));
    }

    @Test
    void onlySupervisorsMayEscalateManually() throws Exception {
        long caseId = createCase();
        assign(caseId, "alice");
        changeStatus(caseId, "ESCALATED", 403);

        mvc.perform(json(post("/api/v1/cases/{id}/status", caseId).with(supervisor()),
                        "{\"status\":\"ESCALATED\",\"comment\":\"customer called the CEO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ESCALATED"))
                .andExpect(jsonPath("$.escalatedAt").isNotEmpty());

        mvc.perform(get("/api/v1/cases/{id}/workflow", caseId).with(viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ESCALATED"))
                .andExpect(jsonPath("$.allowedNextStatuses", hasItem("IN_PROGRESS")))
                .andExpect(jsonPath("$.history[*].toStatus", contains("NEW", "ASSIGNED", "ESCALATED")));
    }

    @Test
    void invalidTransitionsExplainWhatIsAllowed() throws Exception {
        long caseId = createCase();
        mvc.perform(json(post("/api/v1/cases/{id}/status", caseId).with(alice()), "{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Invalid status transition"))
                .andExpect(jsonPath("$.currentStatus").value("NEW"))
                .andExpect(jsonPath("$.allowedStatuses", hasItem("ASSIGNED")));
    }

    @Test
    void categoriesAreValidatedAndOnlyAdminsChangeThem() throws Exception {
        mvc.perform(get("/api/v1/case-categories").with(viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem("BILLING")));
        mvc.perform(json(post("/api/v1/case-categories").with(supervisor()), "{\"code\":\"X\",\"name\":\"X\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(json(post("/api/v1/cases").with(alice()),
                        "{\"title\":\"t\",\"type\":\"CLAIM\",\"priority\":\"LOW\",\"category\":\"NOPE\"}"))
                .andExpect(status().isConflict());

        String code = uniqueCategory();
        mvc.perform(json(put("/api/v1/case-categories/{c}", code).with(admin()),
                        "{\"code\":\"%s\",\"name\":\"Retired\",\"active\":false}".formatted(code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(json(post("/api/v1/cases").with(alice()),
                        "{\"title\":\"t\",\"type\":\"CLAIM\",\"priority\":\"LOW\",\"category\":\"%s\"}".formatted(code)))
                .andExpect(status().isConflict());
    }

    @Test
    void optionalFlagsMayBeLeftOut() throws Exception {
        long caseId = createCase();
        mvc.perform(json(post("/api/v1/cases/{id}/comments", caseId).with(alice()), "{\"text\":\"hello\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.internal").value(false));
    }

    @Test
    void oldStatusNameIsStillAccepted() throws Exception {
        long caseId = createCase();
        assign(caseId, "alice");
        changeStatus(caseId, "IN_PROGRESS", 200);
        changeStatus(caseId, "PENDING_INFO", 200);
        mvc.perform(get("/api/v1/cases/{id}", caseId).with(viewer()))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }
}
