package com.bprr.casemanagement.admin.web;

import com.bprr.casemanagement.admin.application.AdminReportService;
import com.bprr.casemanagement.admin.application.AdminViews.BreakdownSummary;
import com.bprr.casemanagement.admin.application.AdminViews.CaseTrend;
import com.bprr.casemanagement.admin.application.AdminViews.Dashboard;
import com.bprr.casemanagement.admin.application.AdminViews.PrioritySummary;
import com.bprr.casemanagement.admin.application.AdminViews.SlaBreachTrend;
import com.bprr.casemanagement.admin.application.AdminViews.SlaSummary;
import com.bprr.casemanagement.admin.application.AdminViews.StatusSummary;
import com.bprr.casemanagement.admin.application.AdminViews.TeamWorkloads;
import com.bprr.casemanagement.admin.application.AdminViews.UserWorkloads;
import com.bprr.casemanagement.admin.application.TrendInterval;
import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseReportFilter;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * Dashboards and reports for supervisors and administrators. Every endpoint takes the same optional
 * filters: {@code from}, {@code to} (ISO instants; the period cases were opened in, or the trend
 * period), {@code status}, {@code priority}, {@code severity}, {@code type}, {@code category},
 * {@code assignee}, {@code teamId} and {@code openOnly}. SLA figures honour the period, type, priority,
 * severity and category.
 */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Administration", description = "Dashboards, summaries, workload and trends (SUPERVISOR and ADMIN)")
class AdminController {

    /** Request parameters of the common filter. */
    record Filter(Instant from, Instant to, CaseStatus status, CasePriority priority, CaseSeverity severity,
                  CaseType type, String category, String assignee, Long teamId, Boolean openOnly) {

        CaseReportFilter toFilter() {
            return new CaseReportFilter(from, to, status, priority, severity, type, category, assignee, teamId,
                    openOnly);
        }
    }

    private final AdminReportService reports;

    AdminController(AdminReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Case counts, open cases by priority, SLA compliance, deadlines due today, workload")
    Dashboard dashboard(@ModelAttribute Filter filter) {
        return reports.dashboard(filter.toFilter());
    }

    @GetMapping("/cases/status-summary")
    @Operation(summary = "Cases per status")
    StatusSummary statusSummary(@ModelAttribute Filter filter) {
        return reports.statusSummary(filter.toFilter());
    }

    @GetMapping("/cases/priority-summary")
    @Operation(summary = "Cases per priority (all and open) and per severity")
    PrioritySummary prioritySummary(@ModelAttribute Filter filter) {
        return reports.prioritySummary(filter.toFilter());
    }

    @GetMapping("/cases/breakdown")
    @Operation(summary = "Cases per type and per category")
    BreakdownSummary breakdown(@ModelAttribute Filter filter) {
        return reports.breakdown(filter.toFilter());
    }

    @GetMapping("/sla/summary")
    @Operation(summary = "SLA compliance, time to meet, breaches and open clocks per SLA kind")
    SlaSummary slaSummary(@ModelAttribute Filter filter) {
        return reports.slaSummary(filter.toFilter());
    }

    @GetMapping("/users/workload")
    @Operation(summary = "Open, overdue and escalated cases and open tasks per user")
    UserWorkloads userWorkload(@ModelAttribute Filter filter) {
        return reports.userWorkload(filter.toFilter());
    }

    @GetMapping("/teams/workload")
    @Operation(summary = "Open, unassigned, overdue and escalated cases per team")
    TeamWorkloads teamWorkload(@ModelAttribute Filter filter) {
        return reports.teamWorkload(filter.toFilter());
    }

    @GetMapping("/reports/case-trends")
    @Operation(summary = "Cases opened, resolved and closed per day, week or month (default: the last 30 days)")
    CaseTrend caseTrends(@ModelAttribute Filter filter,
                         @Parameter(description = "DAY, WEEK or MONTH") @RequestParam(defaultValue = "DAY")
                         TrendInterval interval) {
        return reports.caseTrend(filter.toFilter(), interval);
    }

    @GetMapping("/reports/sla-breaches")
    @Operation(summary = "Missed SLA deadlines per day, week or month (default: the last 30 days)")
    SlaBreachTrend slaBreaches(@ModelAttribute Filter filter,
                               @Parameter(description = "DAY, WEEK or MONTH") @RequestParam(defaultValue = "DAY")
                               TrendInterval interval) {
        return reports.slaBreachTrend(filter.toFilter(), interval);
    }
}
