package com.bprr.casemanagement.cases.web;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.cases.application.CaseApplicationService;
import com.bprr.casemanagement.cases.application.CaseAssignmentService;
import com.bprr.casemanagement.cases.application.CaseCommands.AddComment;
import com.bprr.casemanagement.cases.application.CaseCommands.Assign;
import com.bprr.casemanagement.cases.application.CaseCommands.ChangeStatus;
import com.bprr.casemanagement.cases.application.CaseCommands.CreateCase;
import com.bprr.casemanagement.cases.application.CaseCommands.Reassign;
import com.bprr.casemanagement.cases.application.CaseCommands.SetParent;
import com.bprr.casemanagement.cases.application.CaseCommands.UpdateCase;
import com.bprr.casemanagement.cases.application.CaseCommentService;
import com.bprr.casemanagement.cases.application.CaseHistoryService;
import com.bprr.casemanagement.cases.application.CaseSearchCriteria;
import com.bprr.casemanagement.cases.application.CaseViews.AssignmentView;
import com.bprr.casemanagement.cases.application.CaseViews.CaseView;
import com.bprr.casemanagement.cases.application.CaseViews.CommentView;
import com.bprr.casemanagement.cases.application.CaseViews.HistoryView;
import com.bprr.casemanagement.cases.application.CaseViews.StatusChangeView;
import com.bprr.casemanagement.cases.application.CaseViews.WorkflowView;
import com.bprr.casemanagement.cases.application.CaseWorkflowService;
import com.bprr.casemanagement.shared.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/cases")
@Tag(name = "Cases", description = "Create, search, link and work cases through their lifecycle")
class CaseController {

    private final CaseApplicationService cases;
    private final CaseWorkflowService workflow;
    private final CaseAssignmentService assignments;
    private final CaseCommentService comments;
    private final CaseHistoryService history;

    CaseController(CaseApplicationService cases, CaseWorkflowService workflow, CaseAssignmentService assignments,
                   CaseCommentService comments, CaseHistoryService history) {
        this.cases = cases;
        this.workflow = workflow;
        this.assignments = assignments;
        this.comments = comments;
        this.history = history;
    }

    @PostMapping
    @Operation(summary = "Open a new case (assigned directly, or routed to a team)")
    ResponseEntity<CaseView> create(@Valid @RequestBody CreateCase request) {
        var created = cases.create(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Search cases with optional filters (paged)")
    PageResponse<CaseView> search(
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(required = false) CasePriority priority,
            @RequestParam(required = false) CaseSeverity severity,
            @RequestParam(required = false) CaseType type,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long teamId,
            @RequestParam(required = false) String assignee,
            @RequestParam(required = false, name = "q") String text,
            @RequestParam(required = false) Boolean overdue,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return cases.search(new CaseSearchCriteria(status, priority, severity, type, category, teamId, assignee,
                text, overdue), pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a case by id")
    CaseView get(@PathVariable Long id) {
        return cases.get(id);
    }

    @GetMapping("/by-number/{caseNumber}")
    @Operation(summary = "Get a case by its case number, e.g. CASE-2026-000001")
    CaseView getByNumber(@PathVariable String caseNumber) {
        return cases.getByNumber(caseNumber);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update the details of a case")
    CaseView update(@PathVariable Long id, @Valid @RequestBody UpdateCase request) {
        return cases.update(id, request);
    }

    @PostMapping("/{id}/status")
    @Operation(summary = "Move a case to another status (checked against the workflow)")
    CaseView changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatus request) {
        workflow.changeStatus(id, request.status(), request.comment());
        return cases.get(id);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Same as POST /{id}/status (kept for existing clients)")
    CaseView changeStatusLegacy(@PathVariable Long id, @Valid @RequestBody ChangeStatus request) {
        return changeStatus(id, request);
    }

    @GetMapping("/{id}/workflow")
    @Operation(summary = "The case's status, the statuses it may move to now, and what blocks closing it")
    WorkflowView workflow(@PathVariable Long id) {
        return workflow.workflow(id);
    }

    @PostMapping("/{id}/assign")
    @Operation(summary = "Assign a case. With no assignee, the case is routed by the routing rules")
    CaseView assign(@PathVariable Long id, @Valid @RequestBody Assign request) {
        assignments.assign(id, request);
        return cases.get(id);
    }

    @PostMapping("/{id}/reassign")
    @Operation(summary = "Give an assigned case to someone else; a reason is required")
    CaseView reassign(@PathVariable Long id, @Valid @RequestBody Reassign request) {
        assignments.reassign(id, request);
        return cases.get(id);
    }

    @PatchMapping("/{id}/assignment")
    @Operation(summary = "Assign or reassign a case (kept for existing clients)")
    CaseView assignLegacy(@PathVariable Long id, @Valid @RequestBody Assign request) {
        assignments.assignOrReassign(id, request);
        return cases.get(id);
    }

    @GetMapping("/{id}/assignments")
    @Operation(summary = "Every assignment of the case, oldest first")
    List<AssignmentView> assignments(@PathVariable Long id) {
        cases.get(id);
        return history.assignments(id);
    }

    @GetMapping("/{id}/status-history")
    @Operation(summary = "Every status change of the case, oldest first")
    List<StatusChangeView> statusHistory(@PathVariable Long id) {
        cases.get(id);
        return history.statusHistory(id);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "The audit trail of a case, oldest first")
    List<HistoryView> history(@PathVariable Long id) {
        cases.get(id);
        return history.timeline(id);
    }

    @PostMapping("/{parentId}/children")
    @Operation(summary = "Open a new case as a child of this case")
    ResponseEntity<CaseView> createChild(@PathVariable Long parentId, @Valid @RequestBody CreateCase request) {
        var created = cases.createChild(parentId, request);
        var location = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/v1/cases/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{parentId}/children")
    @Operation(summary = "The direct child cases of this case")
    List<CaseView> children(@PathVariable Long parentId) {
        return cases.children(parentId);
    }

    @PutMapping("/{id}/parent")
    @Operation(summary = "Make this case a child of another case (cycles and over-deep hierarchies are refused)")
    CaseView setParent(@PathVariable Long id, @Valid @RequestBody SetParent request) {
        return cases.setParent(id, request.parentCaseId());
    }

    @DeleteMapping("/{id}/parent")
    @Operation(summary = "Detach this case from its parent")
    CaseView removeParent(@PathVariable Long id) {
        return cases.removeParent(id);
    }

    @PostMapping({"/{id}/comments", "/{id}/notes"})
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a comment to a case (/notes is kept for existing clients)")
    CommentView addComment(@PathVariable Long id, @Valid @RequestBody AddComment request) {
        return comments.add(id, request);
    }

    @GetMapping({"/{id}/comments", "/{id}/notes"})
    @Operation(summary = "The comments on a case, oldest first")
    List<CommentView> comments(@PathVariable Long id) {
        return comments.list(id);
    }
}
