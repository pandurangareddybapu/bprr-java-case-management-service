package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.application.CaseCommands.CreateTask;
import com.bprr.casemanagement.cases.application.CaseCommands.UpdateTask;
import com.bprr.casemanagement.cases.application.CaseViews.TaskView;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.cases.domain.CaseTask;
import com.bprr.casemanagement.cases.domain.TaskStatus;
import com.bprr.casemanagement.cases.infrastructure.CaseTaskRepository;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.CurrentUser;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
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
    private final CaseQueries queries;
    private final CaseHistoryService history;
    private final CaseEventPublisher events;
    private final CaseViewMapper mapper;
    private final CurrentUser currentUser;
    private final Clock clock;

    CaseTaskService(CaseTaskRepository tasks, CaseQueries queries, CaseHistoryService history,
                    CaseEventPublisher events, CaseViewMapper mapper, CurrentUser currentUser, Clock clock) {
        this.tasks = tasks;
        this.queries = queries;
        this.history = history;
        this.events = events;
        this.mapper = mapper;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    public TaskView create(Long caseId, CreateTask command) {
        var caseFile = queries.require(caseId);
        if (!caseFile.getStatus().isOpen()) {
            throw new BusinessRuleException("Tasks cannot be added to a %s case.".formatted(caseFile.getStatus()));
        }
        var task = tasks.save(new CaseTask(caseFile, command.title(), command.description(),
                blankToNull(command.assignee()), command.dueAt()));
        history.record(caseFile, CaseEventType.TASK_ADDED, null, task.getTitle(), null);
        if (task.getAssignee() != null) {
            events.taskAssigned(task);
        }
        return mapper.toView(task);
    }

    @Transactional(readOnly = true)
    public List<TaskView> list(Long caseId) {
        queries.require(caseId);
        return tasks.findByCaseFileIdOrderByCreatedAtAscIdAsc(caseId).stream().map(mapper::toView).toList();
    }

    /** Open tasks assigned to the current user, soonest due first. */
    @Transactional(readOnly = true)
    public List<TaskView> mine() {
        return tasks.findByAssigneeAndStatusInOrderByDueAtAsc(currentUser.username(),
                        List.of(TaskStatus.OPEN, TaskStatus.IN_PROGRESS))
                .stream().map(mapper::toView).toList();
    }

    public TaskView update(Long caseId, Long taskId, UpdateTask command) {
        queries.require(caseId);
        var task = tasks.findByIdAndCaseFileId(taskId, caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Task", taskId));
        if (!task.getStatus().isOpen()) {
            throw new BusinessRuleException("Task %d is %s and can no longer be changed.".formatted(taskId, task.getStatus()));
        }
        if (command.status() != null && command.status() != task.getStatus()) {
            history.record(task.getCaseFile(), CaseEventType.TASK_UPDATED, task.getStatus().name(),
                    command.status().name(), "task: " + task.getTitle());
            task.setStatus(command.status());
            if (!command.status().isOpen()) {
                task.setCompletedAt(Instant.now(clock));
            }
        }
        String assignee = blankToNull(command.assignee());
        if (assignee != null && !Objects.equals(assignee, task.getAssignee())) {
            history.record(task.getCaseFile(), CaseEventType.TASK_UPDATED, task.getAssignee(), assignee,
                    "task assignee: " + task.getTitle());
            task.setAssignee(assignee);
            events.taskAssigned(task);
        }
        return mapper.toView(task);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
