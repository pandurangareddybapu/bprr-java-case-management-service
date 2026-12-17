package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.CaseStatusTransitions;
import com.bprr.casemanagement.cases.domain.ParentCompletionRule;
import com.bprr.casemanagement.cases.domain.TaskStatus;
import com.bprr.casemanagement.cases.infrastructure.CaseRelationshipRepository;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import com.bprr.casemanagement.cases.infrastructure.CaseTaskRepository;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.CurrentUser;
import com.bprr.casemanagement.shared.ForbiddenOperationException;
import com.bprr.casemanagement.shared.Roles;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Decides whether a case may move to a new status: the transition table plus the business
 * rules (who may escalate, open tasks, open child cases, required resolution comment).
 */
@Service
public class CaseStatusTransitionService {

    private static final List<TaskStatus> OPEN_TASK = List.of(TaskStatus.OPEN, TaskStatus.IN_PROGRESS);
    private static final List<CaseStatus> FINISHED = List.of(CaseStatus.RESOLVED, CaseStatus.CLOSED);

    private final CaseTaskRepository tasks;
    private final CaseRelationshipRepository relationships;
    private final CaseRepository cases;
    private final CaseWorkflowRuleService workflowRules;
    private final CurrentUser currentUser;

    public CaseStatusTransitionService(CaseTaskRepository tasks, CaseRelationshipRepository relationships,
                                       CaseRepository cases, CaseWorkflowRuleService workflowRules,
                                       CurrentUser currentUser) {
        this.tasks = tasks;
        this.relationships = relationships;
        this.cases = cases;
        this.workflowRules = workflowRules;
        this.currentUser = currentUser;
    }

    public void validate(CaseFile caseFile, CaseStatus to, String comment) {
        CaseStatusTransitions.require(caseFile.getStatus(), to);

        if (to == CaseStatus.ESCALATED && !mayEscalate()) {
            throw new ForbiddenOperationException("Only supervisors and administrators can escalate a case.");
        }
        if (to == CaseStatus.ASSIGNED && caseFile.getAssignee() == null) {
            throw new BusinessRuleException("Case %s has no assignee; assign it instead of changing its status."
                    .formatted(caseFile.getCaseNumber()));
        }
        if (to == CaseStatus.RESOLVED || to == CaseStatus.CLOSED) {
            var rules = workflowRules.rulesFor(caseFile.getType());
            if (rules.isBlockResolutionWithOpenTasks()) {
                long openTasks = openTasks(caseFile.getId());
                if (openTasks > 0) {
                    throw new BusinessRuleException("Case %s still has %d open task(s); complete or cancel them first."
                            .formatted(caseFile.getCaseNumber(), openTasks));
                }
            }
            if (rules.getParentCompletionRule() == ParentCompletionRule.ALL_CHILDREN_CLOSED) {
                long openChildren = openChildCases(caseFile.getId());
                if (openChildren > 0) {
                    throw new BusinessRuleException("Case %s still has %d unfinished child case(s); resolve or close them first."
                            .formatted(caseFile.getCaseNumber(), openChildren));
                }
            }
            if (to == CaseStatus.RESOLVED && rules.isRequireResolutionComment() && (comment == null || comment.isBlank())) {
                throw new BusinessRuleException("A resolution comment is required for %s cases."
                        .formatted(caseFile.getType()));
            }
        }
    }

    public boolean mayEscalate() {
        return currentUser.isSystem() || currentUser.hasRole(Roles.SUPERVISOR) || currentUser.hasRole(Roles.ADMIN);
    }

    public long openTasks(Long caseId) {
        return tasks.countByCaseFileIdAndStatusIn(caseId, OPEN_TASK);
    }

    public long openChildCases(Long caseId) {
        var childIds = relationships.findChildIds(caseId);
        return childIds.isEmpty() ? 0 : cases.countByIdInAndStatusNotIn(childIds, FINISHED);
    }
}
