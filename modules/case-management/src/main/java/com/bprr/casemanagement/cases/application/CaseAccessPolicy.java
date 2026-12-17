package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.CaseTask;
import com.bprr.casemanagement.cases.infrastructure.CaseTaskRepository;
import com.bprr.casemanagement.cases.infrastructure.TeamRepository;
import com.bprr.casemanagement.shared.CurrentUser;
import com.bprr.casemanagement.shared.Roles;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Which cases the current user may see (decision D6). Roles add up when a user has several.
 * <ul>
 *   <li>ADMIN, and work without a logged-in user (scheduled jobs): every case</li>
 *   <li>SUPERVISOR: cases of their teams, cases not yet given to a team (the intake queue), and cases
 *       they are assigned to or opened</li>
 *   <li>CASE_WORKER: cases assigned to them, opened by them, of their teams, or with a task assigned to them</li>
 *   <li>VIEWER: cases of their teams, read-only (writes are refused by role)</li>
 * </ul>
 * A user's teams are the active teams they are a member of, plus active teams named like one of their
 * identity provider groups (Keycloak {@code groups} claim). Cases outside the scope answer 404, so their
 * existence is not revealed.
 */
@Component
class CaseAccessPolicy {

    /** What the current user may see, worked out once per call. */
    record Scope(boolean everything, String username, Set<Long> teamIds, boolean unteamed, boolean own,
                 boolean tasks) {
    }

    private final CurrentUser currentUser;
    private final TeamRepository teams;
    private final CaseTaskRepository tasks;

    CaseAccessPolicy(CurrentUser currentUser, TeamRepository teams, CaseTaskRepository tasks) {
        this.currentUser = currentUser;
        this.teams = teams;
        this.tasks = tasks;
    }

    Scope scope() {
        if (currentUser.isSystem() || currentUser.hasRole(Roles.ADMIN)) {
            return new Scope(true, currentUser.username(), Set.of(), true, true, true);
        }
        boolean supervisor = currentUser.hasRole(Roles.SUPERVISOR);
        boolean worker = currentUser.hasRole(Roles.CASE_WORKER);
        return new Scope(false, currentUser.username(), teamIdsOfCurrentUser(), supervisor, supervisor || worker,
                worker);
    }

    boolean canSee(CaseFile c) {
        return canSee(c, scope());
    }

    boolean canSee(CaseFile c, Scope s) {
        if (s.everything()) {
            return true;
        }
        return (c.getTeamId() != null && s.teamIds().contains(c.getTeamId()))
                || (s.unteamed() && c.getTeamId() == null)
                || (s.own() && (Objects.equals(c.getAssignee(), s.username())
                        || Objects.equals(c.getCreatedBy(), s.username())))
                || (s.tasks() && tasks.existsByCaseFileIdAndAssignee(c.getId(), s.username()));
    }

    /** May change what belongs to a visible case: not a viewer-only user, and the case is not closed. */
    boolean canModify(CaseFile c) {
        boolean writer = currentUser.isSystem() || currentUser.hasRole(Roles.ADMIN)
                || currentUser.hasRole(Roles.SUPERVISOR) || currentUser.hasRole(Roles.CASE_WORKER);
        return writer && c.getStatus() != CaseStatus.CLOSED && canSee(c);
    }

    /** The same rule as {@link #canSee}, for searches. */
    static Specification<CaseFile> visibleTo(Scope s) {
        return (root, query, cb) -> {
            if (s.everything()) {
                return cb.conjunction();
            }
            List<Predicate> any = new ArrayList<>();
            if (!s.teamIds().isEmpty()) {
                any.add(root.get("teamId").in(s.teamIds()));
            }
            if (s.unteamed()) {
                any.add(cb.isNull(root.get("teamId")));
            }
            if (s.own()) {
                any.add(cb.equal(root.get("assignee"), s.username()));
                any.add(cb.equal(root.get("createdBy"), s.username()));
            }
            if (s.tasks()) {
                var sub = query.subquery(Long.class);
                var task = sub.from(CaseTask.class);
                sub.select(task.get("id")).where(cb.equal(task.get("caseFile"), root),
                        cb.equal(task.get("assignee"), s.username()));
                any.add(cb.exists(sub));
            }
            return any.isEmpty() ? cb.disjunction() : cb.or(any.toArray(Predicate[]::new));
        };
    }

    private Set<Long> teamIdsOfCurrentUser() {
        Set<Long> ids = new HashSet<>(teams.findActiveTeamIdsOfMember(currentUser.username()));
        var groups = currentUser.groups().stream().map(g -> g.toLowerCase(Locale.ROOT)).toList();
        if (!groups.isEmpty()) {
            ids.addAll(teams.findActiveTeamIdsByLowerCaseName(groups));
        }
        return ids;
    }
}
