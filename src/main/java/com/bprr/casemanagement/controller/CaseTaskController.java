package com.bprr.casemanagement.controller;

import com.bprr.casemanagement.dto.CreateTaskRequest;
import com.bprr.casemanagement.dto.TaskResponse;
import com.bprr.casemanagement.dto.UpdateTaskRequest;
import com.bprr.casemanagement.service.CaseTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Tasks", description = "Work items inside a case")
public class CaseTaskController {

    private final CaseTaskService service;

    public CaseTaskController(CaseTaskService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/cases/{caseId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a task to a case")
    public TaskResponse create(@PathVariable Long caseId, @Valid @RequestBody CreateTaskRequest request) {
        return service.create(caseId, request);
    }

    @GetMapping("/api/v1/cases/{caseId}/tasks")
    @Operation(summary = "List the tasks of a case")
    public List<TaskResponse> list(@PathVariable Long caseId) {
        return service.list(caseId);
    }

    @PatchMapping("/api/v1/cases/{caseId}/tasks/{taskId}")
    @Operation(summary = "Change a task's status and/or assignee")
    public TaskResponse update(@PathVariable Long caseId, @PathVariable Long taskId,
                               @Valid @RequestBody UpdateTaskRequest request) {
        return service.update(caseId, taskId, request);
    }

    @GetMapping("/api/v1/tasks/mine")
    @Operation(summary = "Open tasks assigned to me, soonest due first")
    public List<TaskResponse> mine() {
        return service.mine();
    }
}
