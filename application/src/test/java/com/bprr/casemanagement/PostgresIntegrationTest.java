package com.bprr.casemanagement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the Flyway migrations and a case round-trip against a real PostgreSQL in Docker.
 * Skipped automatically where Docker is not available; runs in CI.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "spring.datasource.url=") // let @ServiceConnection supply the datasource
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    MockMvc mvc;

    @Test
    void migratesAndStoresCasesInPostgres() throws Exception {
        mvc.perform(post("/api/v1/cases").with(user("alice").roles("CASE_WORKER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"On Postgres\",\"type\":\"CLAIM\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/reports/summary").with(user("sam").roles("SUPERVISOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCases").value(1));
    }
}
