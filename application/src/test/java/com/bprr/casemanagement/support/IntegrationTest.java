package com.bprr.casemanagement.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base for full-stack tests (web, security, service, JPA, Flyway) against an in-memory H2 database.
 * All subclasses share one Spring context, so data from other tests may exist: assert on what you created.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    @Autowired
    protected MockMvc mvc;

    protected static RequestPostProcessor worker(String name) {
        return user(name).roles("CASE_WORKER");
    }

    protected static RequestPostProcessor alice() {
        return worker("alice");
    }

    protected static RequestPostProcessor supervisor() {
        return user("sam").roles("SUPERVISOR");
    }

    /** Sees every case: use it to check data, unless the test is about who may see what. */
    protected static RequestPostProcessor admin() {
        return user("admin").roles("ADMIN");
    }

    protected static RequestPostProcessor viewer() {
        return user("victor").roles("VIEWER");
    }

    protected long createCase(String json) throws Exception {
        var result = mvc.perform(post("/api/v1/cases").with(alice())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result.getResponse().getContentAsString());
    }

    protected long createCase() throws Exception {
        return createCase("""
                {"title":"Test case","type":"COMPLAINT","priority":"MEDIUM"}
                """);
    }

    protected void changeStatus(long caseId, String status, int expectedHttpStatus) throws Exception {
        mvc.perform(patch("/api/v1/cases/{id}/status", caseId).with(alice())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"%s\"}".formatted(status)))
                .andExpect(status().is(expectedHttpStatus));
    }

    protected void assign(long caseId, String assignee) throws Exception {
        mvc.perform(patch("/api/v1/cases/{id}/assignment", caseId).with(supervisor())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assignee\":\"%s\"}".formatted(assignee)))
                .andExpect(status().isOk());
    }

    protected static long idOf(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
