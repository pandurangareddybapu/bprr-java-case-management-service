package com.bprr.casemanagement.platform.security;

import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityIntegrationTest extends IntegrationTest {

    private static final String NEW_CASE = """
            {"title":"Security test","type":"CLAIM","priority":"LOW"}
            """;

    @Test
    void anonymousRequestsAreRejected() throws Exception {
        mvc.perform(get("/api/v1/cases")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthAndApiDocsArePublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void viewerCanReadTheirTeamsCasesButNotWrite() throws Exception {
        var team = mvc.perform(post("/api/v1/teams").with(supervisor()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Viewer team %s\"}".formatted(java.util.UUID.randomUUID())))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long teamId = idOf(team);
        mvc.perform(put("/api/v1/teams/{id}/members/victor", teamId).with(supervisor())
                .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false}")).andExpect(status().isOk());
        long id = createCase("{\"title\":\"Team case\",\"type\":\"CLAIM\",\"priority\":\"LOW\",\"teamId\":%d}"
                .formatted(teamId));

        mvc.perform(get("/api/v1/cases/{id}", id).with(viewer())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/cases/{id}", createCase()).with(viewer())).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/cases").with(viewer()).contentType(MediaType.APPLICATION_JSON).content(NEW_CASE))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/cases/{id}/comments", id).with(viewer()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"hi\"}")).andExpect(status().isForbidden());
    }

    @Test
    void onlySupervisorsCanReassignCases() throws Exception {
        long id = createCase();
        mvc.perform(patch("/api/v1/cases/{id}/assignment", id).with(alice())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assignee\":\"bob\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/cases/{id}/assignment", id).with(supervisor())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assignee\":\"bob\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void onlySupervisorsCanDeleteAndSeeReports() throws Exception {
        long id = createCase();
        mvc.perform(delete("/api/v1/cases/{id}/parties/{partyId}", id, 1).with(alice()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/reports/summary").with(alice())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/reports/summary").with(supervisor())).andExpect(status().isOk());
    }

    @Test
    void auditFieldsRecordTheLoggedInUser() throws Exception {
        mvc.perform(post("/api/v1/cases").with(worker("dora")).contentType(MediaType.APPLICATION_JSON).content(NEW_CASE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdBy").value("dora"))
                .andExpect(jsonPath("$.updatedBy").value("dora"));
    }

    @Test
    void wrongBasicCredentialsAreRejected() throws Exception {
        mvc.perform(get("/api/v1/cases").with(httpBasic("nobody", "wrong"))).andExpect(status().isUnauthorized());
    }

    @Test
    void bearerTokenRolesAreHonoured() throws Exception {
        var viewerToken = jwt().authorities(new SimpleGrantedAuthority("ROLE_VIEWER"));
        mvc.perform(get("/api/v1/cases").with(viewerToken)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/cases").with(viewerToken).contentType(MediaType.APPLICATION_JSON).content(NEW_CASE))
                .andExpect(status().isForbidden());
    }

    @Test
    void correlationIdIsEchoedOrGenerated() throws Exception {
        mvc.perform(get("/actuator/health").header("X-Correlation-Id", "abc-123"))
                .andExpect(header().string("X-Correlation-Id", "abc-123"));
        mvc.perform(get("/actuator/health").header("X-Correlation-Id", "bad value\r\n"))
                .andExpect(header().string("X-Correlation-Id",
                        org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
    }
}
