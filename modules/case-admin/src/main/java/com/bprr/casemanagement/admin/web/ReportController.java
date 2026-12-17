package com.bprr.casemanagement.admin.web;

import com.bprr.casemanagement.admin.application.AdminReportService;
import com.bprr.casemanagement.admin.application.LegacyReports;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The original reporting endpoints, kept for existing clients. Prefer {@code /api/v1/admin/**}. */
@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Original dashboard figures (SUPERVISOR and ADMIN); see Administration")
class ReportController {

    private final AdminReportService reports;

    ReportController(AdminReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/summary")
    @Operation(summary = "Case counts by status, priority and type; overdue, escalated and SLA performance",
            deprecated = true)
    LegacyReports.Summary summary() {
        return reports.legacySummary();
    }

    @GetMapping("/workload")
    @Operation(summary = "Open cases, overdue cases and open tasks per assignee", deprecated = true)
    LegacyReports.Workload workload() {
        return reports.legacyWorkload();
    }
}
