package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.application.CaseCommands.PutTeamMember;
import com.bprr.casemanagement.cases.application.CaseCommands.SaveTeam;
import com.bprr.casemanagement.cases.application.CaseViews.TeamMemberView;
import com.bprr.casemanagement.cases.application.CaseViews.TeamView;
import com.bprr.casemanagement.cases.domain.Team;
import com.bprr.casemanagement.cases.infrastructure.TeamRepository;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Teams, their members and the members' skills: the input of case routing. */
@Service
@Transactional
public class TeamService {

    private final TeamRepository teams;

    public TeamService(TeamRepository teams) {
        this.teams = teams;
    }

    @Transactional(readOnly = true)
    public List<TeamView> list() {
        return teams.findAllByOrderByNameAsc().stream().map(TeamService::toView).toList();
    }

    @Transactional(readOnly = true)
    public TeamView get(Long id) {
        return toView(require(id));
    }

    public TeamView create(SaveTeam command) {
        if (teams.findByName(command.name()).isPresent()) {
            throw new BusinessRuleException("Team %s already exists.".formatted(command.name()));
        }
        var team = new Team(command.name(), command.description());
        if (command.active() != null) {
            team.setActive(command.active());
        }
        return toView(teams.save(team));
    }

    public TeamView update(Long id, SaveTeam command) {
        var team = require(id);
        teams.findByName(command.name()).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new BusinessRuleException("Team %s already exists.".formatted(command.name()));
        });
        team.setName(command.name());
        team.setDescription(command.description());
        if (command.active() != null) {
            team.setActive(command.active());
        }
        return toView(team);
    }

    public TeamView putMember(Long teamId, String username, PutTeamMember command) {
        var team = require(teamId);
        team.putMember(username.trim(), command.skills() == null ? Set.of() : command.skills(),
                command.available() == null || command.available());
        return toView(teams.saveAndFlush(team));
    }

    public TeamView removeMember(Long teamId, String username) {
        var team = require(teamId);
        if (!team.removeMember(username)) {
            throw new ResourceNotFoundException("Team member", username);
        }
        return toView(team);
    }

    @Transactional(readOnly = true)
    public boolean exists(Long teamId) {
        return teams.existsById(teamId);
    }

    private Team require(Long id) {
        return teams.findById(id).orElseThrow(() -> new ResourceNotFoundException("Team", id));
    }

    private static TeamView toView(Team t) {
        return new TeamView(t.getId(), t.getName(), t.getDescription(), t.isActive(), t.getMembers().stream()
                .map(m -> new TeamMemberView(m.getUsername(), new TreeSet<>(m.getSkills()), m.isAvailable()))
                .toList());
    }
}
