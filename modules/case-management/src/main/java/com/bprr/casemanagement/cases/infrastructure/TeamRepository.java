package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.Team;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeamRepository extends JpaRepository<Team, Long> {

    Optional<Team> findByName(String name);

    List<Team> findAllByOrderByNameAsc();

    /** Active teams the user is a member of. */
    @org.springframework.data.jpa.repository.Query("""
            select distinct m.team.id from TeamMember m where m.username = :username and m.team.active = true""")
    List<Long> findActiveTeamIdsOfMember(String username);

    /** Active teams whose names match the given (lower-case) group names. */
    @org.springframework.data.jpa.repository.Query(
            "select t.id from Team t where t.active = true and lower(t.name) in :lowerCaseNames")
    List<Long> findActiveTeamIdsByLowerCaseName(java.util.Collection<String> lowerCaseNames);
}
