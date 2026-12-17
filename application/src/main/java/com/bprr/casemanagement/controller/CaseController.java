package com.bprr.casemanagement.controller;

import com.bprr.casemanagement.domain.CasePriority;
import com.bprr.casemanagement.domain.CaseStatus;
import com.bprr.casemanagement.domain.CaseType;
import com.bprr.casemanagement.dto.AddNoteRequest;
import com.bprr.casemanagement.dto.AssignCaseRequest;
import com.bprr.casemanagement.dto.CaseResponse;
import com.bprr.casemanagement.dto.CaseSearchCriteria;
import com.bprr.casemanagement.dto.ChangeStatusRequest;
import com.bprr.casemanagement.dto.CreateCaseRequest;
import com.bprr.casemanagement.dto.HistoryResponse;
import com.bprr.casemanagement.dto.NoteResponse;
import com.bprr.casemanagement.shared.PageResponse;
import com.bprr.casemanagement.dto.UpdateCaseRequest;
import com.bprr.casemanagement.service.CaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/cases")
@Tag(name = "Cases", description = "Create, search and work cases through their lifecycle")
public class CaseController {

    private final CaseService service;

    public CaseController(CaseService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Open a new case")
    public ResponseEntity<CaseResponse> create(@Valid @RequestBody CreateCaseRequest request) {
        var created = service.create(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Search cases with optional filters (paged)")
    public PageResponse<CaseResponse> search(
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(required = false) CasePriority priority,
            @RequestParam(required = false) CaseType type,
            @RequestParam(required = false) String assignee,
            @RequestParam(required = false, name = "q") String text,
            @RequestParam(required = false) Boolean overdue,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.search(new CaseSearchCriteria(status, priority, type, assignee, text, overdue), pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a case by id")
    public CaseResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/by-number/{caseNumber}")
    @Operation(summary = "Get a case by its case number, e.g. CASE-2026-000001")
    public CaseResponse getByNumber(@PathVariable String caseNumber) {
        return service.getByNumber(caseNumber);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update the details of a case")
    public CaseResponse update(@PathVariable Long id, @Valid @RequestBody UpdateCaseRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Move a case to another status (checked against the workflow)")
    public CaseResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest request) {
        return service.changeStatus(id, request);
    }

    @PatchMapping("/{id}/assignment")
    @Operation(summary = "Assign a case to a user")
    public CaseResponse assign(@PathVariable Long id, @Valid @RequestBody AssignCaseRequest request) {
        return service.assign(id, request);
    }

    @PostMapping("/{id}/notes")
    @Operation(summary = "Add a note to a case")
    public ResponseEntity<NoteResponse> addNote(@PathVariable Long id, @Valid @RequestBody AddNoteRequest request) {
        return ResponseEntity.status(201).body(service.addNote(id, request));
    }

    @GetMapping("/{id}/notes")
    @Operation(summary = "List the notes on a case, oldest first")
    public List<NoteResponse> notes(@PathVariable Long id) {
        return service.notes(id);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "The audit trail of a case, oldest first")
    public List<HistoryResponse> history(@PathVariable Long id) {
        return service.history(id);
    }
}
