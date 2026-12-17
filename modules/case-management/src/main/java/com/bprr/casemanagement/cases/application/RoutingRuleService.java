package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.application.CaseCommands.SaveRoutingRule;
import com.bprr.casemanagement.cases.application.CaseViews.RoutingRuleView;
import com.bprr.casemanagement.cases.domain.RoutingRule;
import com.bprr.casemanagement.cases.infrastructure.RoutingRuleRepository;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Routing rules: which team new cases go to. */
@Service
@Transactional
public class RoutingRuleService {

    private final RoutingRuleRepository rules;
    private final TeamService teams;
    private final CaseCategoryService categories;

    public RoutingRuleService(RoutingRuleRepository rules, TeamService teams, CaseCategoryService categories) {
        this.rules = rules;
        this.teams = teams;
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<RoutingRuleView> list() {
        return rules.findAllByOrderByRuleOrderAscIdAsc().stream().map(RoutingRuleService::toView).toList();
    }

    public RoutingRuleView create(SaveRoutingRule command) {
        var rule = new RoutingRule(command.name(), command.ruleOrder(), command.teamId());
        apply(rule, command);
        return toView(rules.save(rule));
    }

    public RoutingRuleView update(Long id, SaveRoutingRule command) {
        var rule = require(id);
        apply(rule, command);
        return toView(rule);
    }

    public void delete(Long id) {
        rules.delete(require(id));
    }

    private void apply(RoutingRule rule, SaveRoutingRule command) {
        if (!teams.exists(command.teamId())) {
            throw new BusinessRuleException("Unknown team: %d".formatted(command.teamId()));
        }
        rule.setName(command.name());
        rule.setRuleOrder(command.ruleOrder());
        rule.setTeamId(command.teamId());
        rule.setCaseType(command.caseType());
        rule.setCategoryCode(command.category() == null || command.category().isBlank()
                ? null : categories.requireActiveCode(command.category()));
        rule.setSeverity(command.severity());
        rule.setPriority(command.priority());
        rule.setRequiredSkill(command.requiredSkill());
        if (command.active() != null) {
            rule.setActive(command.active());
        }
    }

    private RoutingRule require(Long id) {
        return rules.findById(id).orElseThrow(() -> new ResourceNotFoundException("Routing rule", id));
    }

    private static RoutingRuleView toView(RoutingRule r) {
        return new RoutingRuleView(r.getId(), r.getName(), r.getRuleOrder(), r.getCaseType(), r.getCategoryCode(),
                r.getSeverity(), r.getPriority(), r.getTeamId(), r.getRequiredSkill(), r.isActive());
    }
}
