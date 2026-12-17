package com.bprr.casemanagement.report;

import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReportIntegrationTest extends IntegrationTest {

    @Test
    void summaryCountsCasesAndSlaPerformance() throws Exception {
        long resolved = createCase();
        changeStatus(resolved, "RESOLVED", 200);
        createCase();

        mvc.perform(get("/api/v1/reports/summary").with(supervisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCases").value(greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.openCases").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.byStatus.NEW").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.byStatus.CLOSED").value(notNullValue()))
                .andExpect(jsonPath("$.openByPriority.CRITICAL").value(notNullValue()))
                .andExpect(jsonPath("$.resolvedCases").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.resolvedWithinSlaPercent").value(notNullValue()))
                .andExpect(jsonPath("$.averageResolutionHours").value(notNullValue()));
    }

    @Test
    void workloadShowsOpenCasesAndTasksPerAssignee() throws Exception {
        long first = createCase();
        long second = createCase();
        assign(first, "ivy");
        assign(second, "ivy");

        mvc.perform(get("/api/v1/reports/workload").with(supervisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignees[?(@.assignee == 'ivy')].openCases").value(2))
                .andExpect(jsonPath("$.assignees[?(@.assignee == 'ivy')].overdueCases").value(0));
    }
}
