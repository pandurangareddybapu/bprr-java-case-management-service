package com.bprr.casemanagement.platform.security;

import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who sees which case (decision D6). Team "Blue" has worker wendy, supervisor sue and viewer vera;
 * cases: one of team Blue, one without a team (opened by alice), one of team Red (opened by an admin).
 */
class CaseAccessIntegrationTest extends IntegrationTest {

    private String tag;
    private String blueName;
    private long blue;
    private long red;
    private long blueCase;
    private long noTeamCase;
    private long redCase;

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static RequestPostProcessor supervisorNamed(String name) {
        return user(name).roles("SUPERVISOR");
    }

    private static RequestPostProcessor viewerNamed(String name) {
        return user(name).roles("VIEWER");
    }

    private long team(String name) throws Exception {
        return idOf(mvc.perform(json(post("/api/v1/teams").with(admin()), "{\"name\":\"%s\"}".formatted(name)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private void member(long team, String username) throws Exception {
        // not available, so routing never assigns cases to them: the test decides who is assigned
        mvc.perform(json(put("/api/v1/teams/{id}/members/{u}", team, username).with(admin()), "{\"available\":false}"))
                .andExpect(status().isOk());
    }

    private long caseAs(RequestPostProcessor who, String extra) throws Exception {
        String body = "{\"title\":\"Access %s\",\"type\":\"CLAIM\",\"priority\":\"LOW\"%s}".formatted(tag, extra);
        return idOf(mvc.perform(json(post("/api/v1/cases").with(who), body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private void sees(RequestPostProcessor who, long caseId, boolean visible) throws Exception {
        mvc.perform(get("/api/v1/cases/{id}", caseId).with(who))
                .andExpect(status().is(visible ? 200 : 404));
    }

    @BeforeEach
    void data() throws Exception {
        tag = UUID.randomUUID().toString().substring(0, 8);
        blueName = "Blue " + tag;
        blue = team(blueName);
        red = team("Red " + tag);
        member(blue, "wendy");
        member(blue, "sue");
        member(blue, "vera");
        blueCase = caseAs(alice(), ",\"teamId\":%d".formatted(blue));
        noTeamCase = caseAs(alice(), "");
        redCase = caseAs(admin(), ",\"teamId\":%d".formatted(red));
    }

    @Test
    void workersSeeTheirTeamsCasesAndCasesTheyWorkOn() throws Exception {
        sees(worker("wendy"), blueCase, true);
        sees(worker("wendy"), noTeamCase, false);
        sees(worker("wendy"), redCase, false);

        // opening a case or getting a task on it makes it visible to a worker
        sees(alice(), noTeamCase, true);
        sees(worker("tess"), redCase, false);
        mvc.perform(json(post("/api/v1/cases/{id}/tasks", redCase).with(admin()),
                "{\"title\":\"Check\",\"assignee\":\"tess\"}")).andExpect(status().isCreated());
        sees(worker("tess"), redCase, true);

        sees(worker("otto"), blueCase, false);
        mvc.perform(get("/api/v1/cases").param("q", tag).with(worker("wendy")))
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder((int) blueCase)));
        mvc.perform(get("/api/v1/cases").param("q", tag).with(worker("otto")))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void supervisorsSeeTheirTeamsAndTheIntakeQueue() throws Exception {
        sees(supervisorNamed("sue"), blueCase, true);
        sees(supervisorNamed("sue"), noTeamCase, true);
        sees(supervisorNamed("sue"), redCase, false);
        sees(supervisorNamed("sid"), blueCase, false);
        sees(supervisorNamed("sid"), noTeamCase, true);
        sees(admin(), redCase, true);

        mvc.perform(get("/api/v1/cases").param("q", tag).with(supervisorNamed("sue")))
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder((int) blueCase, (int) noTeamCase)));
        mvc.perform(get("/api/v1/cases").param("q", tag).with(admin()))
                .andExpect(jsonPath("$.content", hasSize(3)));
    }

    @Test
    void viewersOnlyReadTheirTeamsCases() throws Exception {
        sees(viewerNamed("vera"), blueCase, true);
        sees(viewerNamed("vera"), noTeamCase, false);
        sees(viewerNamed("vera"), redCase, false);
        mvc.perform(get("/api/v1/cases/{id}/history", redCase).with(viewerNamed("vera")))
                .andExpect(status().isNotFound());
    }

    @Test
    void identityProviderGroupsCountAsTeams() throws Exception {
        var gus = jwt().jwt(j -> j.subject("gus").claim("preferred_username", "gus")
                        .claim("groups", List.of("/Staff/" + blueName)))
                .authorities(new SimpleGrantedAuthority("ROLE_CASE_WORKER"));
        sees(gus, blueCase, true);
        sees(gus, redCase, false);
    }

    @Test
    void documentsFollowTheCasesAccessRules() throws Exception {
        var file = new MockMultipartFile("file", "note.txt", "text/plain", "hello".getBytes());
        long doc = idOf(mvc.perform(multipart("/api/v1/cases/{id}/documents", blueCase).file(file).with(worker("wendy")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        mvc.perform(get("/api/v1/documents/{id}/download", doc).with(viewerNamed("vera"))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/documents/{id}/download", doc).with(worker("otto"))).andExpect(status().isNotFound());
        mvc.perform(multipart("/api/v1/cases/{id}/documents", redCase).file(file).with(worker("wendy")))
                .andExpect(status().isNotFound());
        mvc.perform(multipart("/api/v1/cases/{id}/documents", blueCase).file(file).with(viewerNamed("vera")))
                .andExpect(status().isForbidden());
    }

    @Test
    void childCasesOutsideTheScopeAreLeftOut() throws Exception {
        long hiddenChild = caseAs(admin(), ",\"teamId\":%d".formatted(red));
        mvc.perform(json(put("/api/v1/cases/{id}/parent", hiddenChild).with(admin()),
                "{\"parentCaseId\":%d}".formatted(blueCase))).andExpect(status().isOk());

        mvc.perform(get("/api/v1/cases/{id}/children", blueCase).with(worker("wendy")))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/v1/cases/{id}/children", blueCase).with(admin()))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void twoSimultaneousAssignmentsOneWinsTheOtherGets409() throws Exception {
        long id = caseAs(admin(), "");
        var barrier = new CyclicBarrier(2);
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (String assignee : List.of("una", "ulf")) {
            attempts.add(() -> {
                barrier.await();
                return mvc.perform(json(post("/api/v1/cases/{id}/assign", id).with(admin()),
                        "{\"assignee\":\"%s\"}".formatted(assignee))).andReturn().getResponse().getStatus();
            });
        }
        try (var pool = Executors.newFixedThreadPool(2)) {
            var statuses = pool.invokeAll(attempts).stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).toList();
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        }
    }
}
