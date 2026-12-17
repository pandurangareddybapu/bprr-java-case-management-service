package com.bprr.casemanagement.service;

import com.bprr.casemanagement.domain.CaseEventType;
import com.bprr.casemanagement.domain.CaseFile;
import com.bprr.casemanagement.domain.CaseTask;
import com.bprr.casemanagement.domain.TaskStatus;
import com.bprr.casemanagement.dto.CreateTaskRequest;
import com.bprr.casemanagement.dto.TaskResponse;
import com.bprr.casemanagement.dto.UpdateTaskRequest;
import com.bprr.casemanagement.event.CaseDomainEvent;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import com.bprr.casemanagement.mapper.CaseMapper;
import com.bprr.casemanagement.repository.CaseTaskRepository;
import com.bprr.casemanagement.shared.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Tasks inside a case. DONE and CANCELLED are final. */
@Service
@Transactional
public class CaseTaskService {

    private final CaseTaskRepository tasks;
    private final CaseLookup lookup;
    private final CaseMapper mapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final CurrentUser currentUser;

    public CaseTaskService(CaseTaskRepository tasks, CaseLookup lookup, CaseMapper mapper,
                           ApplicationEventPublisher events, Clock clock, CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.tasks = tasks;
        this.lookup = lookup;
        this.mapper = mapper;
        this.events = events;
        this.clock = clock;
    }

    public TaskResponse create(Long caseId, CreateTaskRequest request) {
        CaseFile caseFile = lookup.require(caseId);
        if (!caseFile.getStatus().isOpen()) {
            throw new BusinessRuleException("Tasks cannot be added to a %s case.".formatted(caseFile.getStatus()));
        }
        var task = tasks.save(new CaseTask(caseFile, request.title(), request.description(), blankToNull(request.assignee()),
                request.dueAt()));
        lookup.record(caseFile, CaseEventType.TASK_ADDED, null, task.getTitle(), null);
        publishAssigned(task);
        return mapper.toResponse(task);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(Long caseId) {
        lookup.require(caseId);
        return tasks.findByCaseFileIdOrderByCreatedAtAscIdAsc(caseId).stream().map(mapper::toResponse).toList();
    }

    /** Open tasks assigned to the current user, soonest due first. */
    @Transactional(readOnly = true)
    public List<TaskResponse> mine() {
        return tasks.findByAssigneeAndStatusInOrderByDueAtAsc(currentUser.username(),
                        List.of(TaskStatus.OPEN, TaskStatus.IN_PROGRESS))
                .stream().map(mapper::toResponse).toList();
    }

    public TaskResponse update(Long caseId, Long taskId, UpdateTaskRequest request) {
        var task = tasks.findByIdAndCaseFileId(taskId, caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Task", taskId));
        if (!task.getStatus().isOpen()) {
            throw new BusinessRuleException("Task %d is %s and can no longer be changed.".formatted(taskId, task.getStatus()));
        }
        if (request.status() != null && request.status() != task.getStatus()) {
            lookup.record(task.getCaseFile(), CaseEventType.TASK_UPDATED, task.getStatus().name(), request.status().name(),
                    "task: " + task.getTitle());
            task.setStatus(request.status());
            if (!request.status().isOpen()) {
                task.setCompletedAt(Instant.now(clock));
            }
        }
        String assignee = blankToNull(request.assignee());
        if (assignee != null && !Objects.equals(assignee, task.getAssignee())) {
            lookup.record(task.getCaseFile(), CaseEventType.TASK_UPDATED, task.getAssignee(), assignee,
                    "task assignee: " + task.getTitle());
            task.setAssignee(assignee);
            publishAssigned(task);
        }
        return mapper.toResponse(task);
    }

    private void publishAssigned(CaseTask task) {
        if (task.getAssignee() != null) {
            events.publishEvent(new CaseDomainEvent.TaskAssigned(task.getCaseFile().getId(),
                    task.getCaseFile().getCaseNumber(), task.getId(), task.getTitle(), task.getAssignee(),
                    currentUser.username()));
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
