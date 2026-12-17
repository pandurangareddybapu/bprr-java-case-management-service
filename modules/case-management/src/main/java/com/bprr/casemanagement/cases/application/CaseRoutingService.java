package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.domain.CaseDomainService;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.Team;
import com.bprr.casemanagement.cases.domain.TeamMember;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import com.bprr.casemanagement.cases.infrastructure.RoutingRuleRepository;
import com.bprr.casemanagement.cases.infrastructure.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Rule-based routing. The first active routing rule matching the case's type, category,
 * severity and priority picks a team (and optionally a required skill); within the team the
 * available member with that skill and the fewest open cases gets the case.
 */
@Service
@Transactional(readOnly = true)
public class CaseRoutingService {

    /** Where routing sends a case. {@code assignee} is null when no team member can take it. */
    public record RoutingDecision(Long teamId, String assignee, String reason) {
    }

    private final RoutingRuleRepository rules;
    private final TeamRepository teams;
    private final CaseRepository cases;
    private final CaseDomainService domain;

    public CaseRoutingService(RoutingRuleRepository rules, TeamRepository teams, CaseRepository cases,
                              CaseDomainService domain) {
        this.rules = rules;
        this.teams = teams;
        this.cases = cases;
        this.domain = domain;
    }

    /**
     * @param teamId route within this team instead of using the rules (may be null)
     */
    public Optional<RoutingDecision> route(CaseFile caseFile, Long teamId) {
        if (teamId != null) {
            return teams.findById(teamId).filter(Team::isActive)
                    .map(team -> decide(team, null, "team " + team.getName()));
        }
        for (var rule : rules.findByActiveTrueOrderByRuleOrderAscIdAsc()) {
            if (rule.matches(caseFile)) {
                var team = teams.findById(rule.getTeamId()).filter(Team::isActive);
                if (team.isPresent()) {
                    return Optional.of(decide(team.get(), rule.getRequiredSkill(), "rule " + rule.getName()));
                }
            }
        }
        return Optional.empty();
    }

    private RoutingDecision decide(Team team, String requiredSkill, String reason) {
        var members = team.getMembers();
        Map<String, Long> openCases = new HashMap<>();
        if (!members.isEmpty()) {
            for (Object[] row : cases.countOpenCasesByAssignee(members.stream().map(TeamMember::getUsername).toList())) {
                openCases.put((String) row[0], ((Number) row[1]).longValue());
            }
        }
        String assignee = domain.pickAssignee(members, requiredSkill, openCases)
                .map(TeamMember::getUsername)
                .orElse(null);
        return new RoutingDecision(team.getId(), assignee, reason);
    }
}
