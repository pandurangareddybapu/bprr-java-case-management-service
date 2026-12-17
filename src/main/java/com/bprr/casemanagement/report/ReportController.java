package com.bprr.casemanagement.report;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Dashboard figures (SUPERVISOR and ADMIN only)")
public class ReportController {

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    @Operation(summary = "Case counts by status, priority and type; overdue, escalated and SLA performance")
    public ReportDtos.Summary summary() {
        return service.summary();
    }

    @GetMapping("/workload")
    @Operation(summary = "Open cases, overdue cases and open tasks per assignee")
    public ReportDtos.Workload workload() {
        return service.workload();
    }
}
