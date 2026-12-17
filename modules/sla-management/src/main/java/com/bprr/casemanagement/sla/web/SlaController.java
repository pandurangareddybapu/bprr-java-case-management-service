package com.bprr.casemanagement.sla.web;

import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.shared.PageResponse;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import com.bprr.casemanagement.sla.api.CaseSlaStatus;
import com.bprr.casemanagement.sla.api.SlaApi;
import com.bprr.casemanagement.sla.application.SlaAdminService;
import com.bprr.casemanagement.sla.application.SlaCommands.SaveCalendar;
import com.bprr.casemanagement.sla.application.SlaCommands.SavePolicy;
import com.bprr.casemanagement.sla.application.SlaMonitorService;
import com.bprr.casemanagement.sla.application.SlaQueryService;
import com.bprr.casemanagement.sla.application.SlaViews.BreachView;
import com.bprr.casemanagement.sla.application.SlaViews.CalendarView;
import com.bprr.casemanagement.sla.application.SlaViews.Dashboard;
import com.bprr.casemanagement.sla.application.SlaViews.EscalationView;
import com.bprr.casemanagement.sla.application.SlaViews.MonitoringRunView;
import com.bprr.casemanagement.sla.application.SlaViews.PolicyView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/sla")
@Validated
@Tag(name = "SLA", description = "SLA policies, business calendars, case deadlines, breaches and escalations")
class SlaController {

    private final SlaApi sla;
    private final SlaAdminService admin;
    private final SlaQueryService queries;
    private final SlaMonitorService monitor;

    SlaController(SlaApi sla, SlaAdminService admin, SlaQueryService queries, SlaMonitorService monitor) {
        this.sla = sla;
        this.admin = admin;
        this.queries = queries;
        this.monitor = monitor;
    }

    @GetMapping("/cases/{caseId}")
    @Operation(summary = "The response and resolution SLA of a case")
    CaseSlaStatus caseSla(@PathVariable Long caseId) {
        return sla.status(CaseId.of(caseId)).orElseThrow(() -> new ResourceNotFoundException("SLA of case", caseId));
    }

    @GetMapping("/policies")
    @Operation(summary = "All SLA policies")
    List<PolicyView> policies() {
        return admin.policies();
    }

    @GetMapping("/policies/{id}")
    @Operation(summary = "One SLA policy")
    PolicyView policy(@PathVariable Long id) {
        return admin.policy(id);
    }

    @PostMapping("/policies")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an SLA policy (admin)")
    PolicyView createPolicy(@Valid @RequestBody SavePolicy request) {
        return admin.createPolicy(request);
    }

    @PutMapping("/policies/{id}")
    @Operation(summary = "Change an SLA policy (admin). Running clocks keep their deadline")
    PolicyView updatePolicy(@PathVariable Long id, @Valid @RequestBody SavePolicy request) {
        return admin.updatePolicy(id, request);
    }

    @DeleteMapping("/policies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an unused SLA policy (admin)")
    void deletePolicy(@PathVariable Long id) {
        admin.deletePolicy(id);
    }

    @GetMapping("/calendars")
    @Operation(summary = "All business calendars")
    List<CalendarView> calendars() {
        return admin.calendars();
    }

    @GetMapping("/calendars/{id}")
    @Operation(summary = "One business calendar")
    CalendarView calendar(@PathVariable Long id) {
        return admin.calendar(id);
    }

    @PostMapping("/calendars")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a business calendar (admin)")
    CalendarView createCalendar(@Valid @RequestBody SaveCalendar request) {
        return admin.createCalendar(request);
    }

    @PutMapping("/calendars/{id}")
    @Operation(summary = "Change a business calendar's hours, holidays or time zone (admin)")
    CalendarView updateCalendar(@PathVariable Long id, @Valid @RequestBody SaveCalendar request) {
        return admin.updateCalendar(id, request);
    }

    @GetMapping("/breaches")
    @Operation(summary = "Missed SLA deadlines, newest first")
    PageResponse<BreachView> breaches(@RequestParam(required = false) Long caseId,
                                      @RequestParam(required = false) Instant from,
                                      @RequestParam(required = false) Instant to,
                                      @PageableDefault(size = 20, sort = "detectedAt", direction = Sort.Direction.DESC)
                                      Pageable pageable) {
        return queries.breaches(caseId, from, to, pageable);
    }

    @GetMapping("/escalations")
    @Operation(summary = "Escalation levels reached, newest first")
    PageResponse<EscalationView> escalations(@RequestParam(required = false) Long caseId,
                                             @RequestParam(required = false) Instant from,
                                             @RequestParam(required = false) Instant to,
                                             @PageableDefault(size = 20, sort = "escalatedAt",
                                                     direction = Sort.Direction.DESC) Pageable pageable) {
        return queries.escalations(caseId, from, to, pageable);
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Running, paused, approaching and breached clocks; compliance over the last N days")
    Dashboard dashboard(@RequestParam(defaultValue = "30") @Min(1) @Max(366) int days) {
        return queries.dashboard(days);
    }

    @GetMapping("/monitoring-runs")
    @Operation(summary = "Recent runs of the SLA monitor")
    PageResponse<MonitoringRunView> monitoringRuns(@PageableDefault(size = 20) Pageable pageable) {
        return queries.monitoringRuns(pageable);
    }

    @PostMapping("/monitoring-runs")
    @Operation(summary = "Run the SLA monitor now (admin)")
    SlaMonitorService.RunResult runMonitor() {
        return monitor.runOnce();
    }
}
