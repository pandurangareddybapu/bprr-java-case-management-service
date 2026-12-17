package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.application.CaseCommands.Assign;
import com.bprr.casemanagement.cases.application.CaseCommands.Reassign;
import com.bprr.casemanagement.cases.domain.AssignmentType;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.Team;
import com.bprr.casemanagement.cases.infrastructure.TeamRepository;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Manual assignment, reassignment and automatic (rule-based) assignment.
 * Every change is recorded in the assignment history and published as an event.
 * Assigning a NEW or REOPENED case moves it to ASSIGNED.
 */
@Service
@Transactional
public class CaseAssignmentService {

    private final CaseQueries queries;
    private final CaseRoutingService routing;
    private final CaseWorkflowService workflow;
    private final CaseHistoryService history;
    private final CaseEventPublisher events;
    private final TeamRepository teams;

    CaseAssignmentService(CaseQueries queries, CaseRoutingService routing, CaseWorkflowService workflow,
                          CaseHistoryService history, CaseEventPublisher events, TeamRepository teams) {
        this.queries = queries;
        this.routing = routing;
        this.workflow = workflow;
        this.history = history;
        this.events = events;
        this.teams = teams;
    }

    public CaseFile assign(Long caseId, Assign command) {
        var caseFile = queries.require(caseId);
        requireOpen(caseFile);
        if (caseFile.getAssignee() != null && !Objects.equals(caseFile.getAssignee(), command.assignee())) {
            throw new BusinessRuleException("Case %s is already assigned to %s; reassign it instead."
                    .formatted(caseFile.getCaseNumber(), caseFile.getAssignee()));
        }
        assignOrRoute(caseFile, command.assignee(), command.teamId(), command.reason(), AssignmentType.MANUAL);
        return caseFile;
    }

    public CaseFile reassign(Long caseId, Reassign command) {
        var caseFile = queries.require(caseId);
        requireOpen(caseFile);
        if (caseFile.getAssignee() == null) {
            throw new BusinessRuleException("Case %s is not assigned yet; assign it instead."
                    .formatted(caseFile.getCaseNumber()));
        }
        assignOrRoute(caseFile, command.assignee(), command.teamId(), command.reason(), AssignmentType.REASSIGNMENT);
        return caseFile;
    }

    /** Legacy {@code PATCH /assignment}: assigns or reassigns, whichever applies. */
    public CaseFile assignOrReassign(Long caseId, Assign command) {
        var caseFile = queries.require(caseId);
        return caseFile.getAssignee() == null
                ? assign(caseId, command)
                : reassign(caseId, new Reassign(command.assignee(), command.teamId(), command.reason()));
    }

    /** Called for new cases: route with the routing rules (or within the given team). */
    void autoAssign(CaseFile caseFile, Long teamId) {
        assignOrRoute(caseFile, null, teamId, null, AssignmentType.AUTOMATIC);
    }

    void assignTo(CaseFile caseFile, String assignee, Long teamId) {
        assignOrRoute(caseFile, assignee, teamId, null, AssignmentType.MANUAL);
    }

    private void assignOrRoute(CaseFile caseFile, String assignee, Long teamId, String reason, AssignmentType type) {
        if (teamId != null) {
            requireActiveTeam(teamId);
        }
        Long newTeam = teamId != null ? teamId : caseFile.getTeamId();
        String newAssignee = blankToNull(assignee);
        boolean automatic = false;
        if (newAssignee == null) {
            var decision = routing.route(caseFile, teamId);
            if (decision.isEmpty()) {
                if (type != AssignmentType.AUTOMATIC) {
                    throw new BusinessRuleException("No routing rule or team matches case %s; name an assignee."
                            .formatted(caseFile.getCaseNumber()));
                }
                return;
            }
            newTeam = decision.get().teamId();
            newAssignee = decision.get().assignee();
            reason = reason == null ? decision.get().reason() : reason;
            automatic = true;
        }
        changeTeam(caseFile, newTeam);
        if (newAssignee == null || Objects.equals(newAssignee, caseFile.getAssignee())) {
            return; // routed to a team with nobody available, or nothing changes
        }
        String previous = caseFile.getAssignee();
        caseFile.setAssignee(newAssignee);
        AssignmentType recorded = previous != null ? AssignmentType.REASSIGNMENT
                : automatic ? AssignmentType.AUTOMATIC : AssignmentType.MANUAL;
        history.recordAssignment(caseFile, previous, newAssignee, caseFile.getTeamId(), recorded, reason);
        if (previous == null) {
            events.assigned(caseFile, automatic);
        } else {
            events.reassigned(caseFile, previous, reason);
        }
        if (caseFile.getStatus() == CaseStatus.NEW || caseFile.getStatus() == CaseStatus.REOPENED) {
            workflow.applyAutomatic(caseFile, CaseStatus.ASSIGNED, "auto: case assigned");
        }
    }

    private void changeTeam(CaseFile caseFile, Long teamId) {
        if (teamId != null && !teamId.equals(caseFile.getTeamId())) {
            history.record(caseFile, CaseEventType.TEAM_CHANGED,
                    caseFile.getTeamId() == null ? null : caseFile.getTeamId().toString(), teamId.toString(), null);
            caseFile.setTeamId(teamId);
        }
    }

    private Team requireActiveTeam(Long teamId) {
        var team = teams.findById(teamId).orElseThrow(() -> new ResourceNotFoundException("Team", teamId));
        if (!team.isActive()) {
            throw new BusinessRuleException("Team %s is inactive.".formatted(team.getName()));
        }
        return team;
    }

    private static void requireOpen(CaseFile caseFile) {
        if (!caseFile.getStatus().isOpen()) {
            throw new BusinessRuleException("Case %s is %s; reopen it before assigning it."
                    .formatted(caseFile.getCaseNumber(), caseFile.getStatus()));
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
