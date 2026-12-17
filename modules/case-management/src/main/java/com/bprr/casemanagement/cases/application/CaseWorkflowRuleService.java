package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.cases.application.CaseCommands.UpdateWorkflowRule;
import com.bprr.casemanagement.cases.application.CaseViews.WorkflowRuleView;
import com.bprr.casemanagement.cases.domain.CaseWorkflowRule;
import com.bprr.casemanagement.cases.infrastructure.CaseWorkflowRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/** Per-case-type workflow and closure rules. A type without a row uses the defaults. */
@Service
@Transactional
public class CaseWorkflowRuleService {

    private final CaseWorkflowRuleRepository rules;

    public CaseWorkflowRuleService(CaseWorkflowRuleRepository rules) {
        this.rules = rules;
    }

    @Transactional(readOnly = true)
    public CaseWorkflowRule rulesFor(CaseType type) {
        return rules.findByCaseType(type).orElseGet(() -> CaseWorkflowRule.defaultsFor(type));
    }

    @Transactional(readOnly = true)
    public List<WorkflowRuleView> list() {
        return Arrays.stream(CaseType.values()).map(t -> toView(rulesFor(t))).toList();
    }

    @Transactional(readOnly = true)
    public WorkflowRuleView get(CaseType type) {
        return toView(rulesFor(type));
    }

    public WorkflowRuleView update(CaseType type, UpdateWorkflowRule command) {
        var rule = rules.findByCaseType(type).orElseGet(() -> rules.save(new CaseWorkflowRule(type)));
        rule.setParentCompletionRule(command.parentCompletionRule());
        // Omitted flags keep their current value
        if (command.blockResolutionWithOpenTasks() != null) {
            rule.setBlockResolutionWithOpenTasks(command.blockResolutionWithOpenTasks());
        }
        if (command.requireResolutionComment() != null) {
            rule.setRequireResolutionComment(command.requireResolutionComment());
        }
        return toView(rule);
    }

    static WorkflowRuleView toView(CaseWorkflowRule r) {
        return new WorkflowRuleView(r.getCaseType(), r.getParentCompletionRule(), r.isBlockResolutionWithOpenTasks(),
                r.isRequireResolutionComment());
    }
}
