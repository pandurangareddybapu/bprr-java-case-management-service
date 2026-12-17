package com.bprr.casemanagement.cases.web;

import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.cases.application.CaseCategoryService;
import com.bprr.casemanagement.cases.application.CaseCommands.PutTeamMember;
import com.bprr.casemanagement.cases.application.CaseCommands.SaveCategory;
import com.bprr.casemanagement.cases.application.CaseCommands.SaveRoutingRule;
import com.bprr.casemanagement.cases.application.CaseCommands.SaveTeam;
import com.bprr.casemanagement.cases.application.CaseCommands.UpdateWorkflowRule;
import com.bprr.casemanagement.cases.application.CaseViews.CategoryView;
import com.bprr.casemanagement.cases.application.CaseViews.RoutingRuleView;
import com.bprr.casemanagement.cases.application.CaseViews.TeamView;
import com.bprr.casemanagement.cases.application.CaseViews.WorkflowRuleView;
import com.bprr.casemanagement.cases.application.CaseWorkflowRuleService;
import com.bprr.casemanagement.cases.application.RoutingRuleService;
import com.bprr.casemanagement.cases.application.TeamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Reference data the case module runs on: categories, workflow rules, teams and routing rules. */
@RestController
@Tag(name = "Case configuration", description = "Categories, workflow rules, teams and routing rules")
class CaseConfigurationController {

    private final CaseCategoryService categories;
    private final CaseWorkflowRuleService workflowRules;
    private final TeamService teams;
    private final RoutingRuleService routingRules;

    CaseConfigurationController(CaseCategoryService categories, CaseWorkflowRuleService workflowRules,
                                TeamService teams, RoutingRuleService routingRules) {
        this.categories = categories;
        this.workflowRules = workflowRules;
        this.teams = teams;
        this.routingRules = routingRules;
    }

    @GetMapping("/api/v1/case-categories")
    @Operation(summary = "All case categories")
    List<CategoryView> categories() {
        return categories.list();
    }

    @PostMapping("/api/v1/case-categories")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a case category (admin)")
    CategoryView createCategory(@Valid @RequestBody SaveCategory request) {
        return categories.create(request);
    }

    @PutMapping("/api/v1/case-categories/{code}")
    @Operation(summary = "Change or deactivate a case category (admin)")
    CategoryView updateCategory(@PathVariable String code, @Valid @RequestBody SaveCategory request) {
        return categories.update(code, request);
    }

    @GetMapping("/api/v1/case-workflows")
    @Operation(summary = "The workflow rules of every case type")
    List<WorkflowRuleView> workflowRules() {
        return workflowRules.list();
    }

    @GetMapping("/api/v1/case-workflows/{caseType}")
    @Operation(summary = "The workflow rules of one case type")
    WorkflowRuleView workflowRule(@PathVariable CaseType caseType) {
        return workflowRules.get(caseType);
    }

    @PutMapping("/api/v1/case-workflows/{caseType}")
    @Operation(summary = "Change the workflow rules of a case type (admin)")
    WorkflowRuleView updateWorkflowRule(@PathVariable CaseType caseType,
                                        @Valid @RequestBody UpdateWorkflowRule request) {
        return workflowRules.update(caseType, request);
    }

    @GetMapping("/api/v1/teams")
    @Operation(summary = "All teams with their members and skills")
    List<TeamView> teams() {
        return teams.list();
    }

    @GetMapping("/api/v1/teams/{id}")
    @Operation(summary = "One team")
    TeamView team(@PathVariable Long id) {
        return teams.get(id);
    }

    @PostMapping("/api/v1/teams")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a team (supervisor or admin)")
    TeamView createTeam(@Valid @RequestBody SaveTeam request) {
        return teams.create(request);
    }

    @PutMapping("/api/v1/teams/{id}")
    @Operation(summary = "Rename, describe or deactivate a team (supervisor or admin)")
    TeamView updateTeam(@PathVariable Long id, @Valid @RequestBody SaveTeam request) {
        return teams.update(id, request);
    }

    @PutMapping("/api/v1/teams/{id}/members/{username}")
    @Operation(summary = "Add a member to a team, or change their skills and availability")
    TeamView putMember(@PathVariable Long id, @PathVariable String username,
                       @Valid @RequestBody PutTeamMember request) {
        return teams.putMember(id, username, request);
    }

    @DeleteMapping("/api/v1/teams/{id}/members/{username}")
    @Operation(summary = "Remove a member from a team")
    TeamView removeMember(@PathVariable Long id, @PathVariable String username) {
        return teams.removeMember(id, username);
    }

    @GetMapping("/api/v1/routing-rules")
    @Operation(summary = "Routing rules, in the order they are tried")
    List<RoutingRuleView> routingRules() {
        return routingRules.list();
    }

    @PostMapping("/api/v1/routing-rules")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a routing rule (admin)")
    RoutingRuleView createRoutingRule(@Valid @RequestBody SaveRoutingRule request) {
        return routingRules.create(request);
    }

    @PutMapping("/api/v1/routing-rules/{id}")
    @Operation(summary = "Change a routing rule (admin)")
    RoutingRuleView updateRoutingRule(@PathVariable Long id, @Valid @RequestBody SaveRoutingRule request) {
        return routingRules.update(id, request);
    }

    @DeleteMapping("/api/v1/routing-rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a routing rule (admin)")
    void deleteRoutingRule(@PathVariable Long id) {
        routingRules.delete(id);
    }
}
