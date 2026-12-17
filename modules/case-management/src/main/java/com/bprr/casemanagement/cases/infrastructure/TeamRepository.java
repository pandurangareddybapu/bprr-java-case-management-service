package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.Team;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeamRepository extends JpaRepository<Team, Long> {

    Optional<Team> findByName(String name);

    List<Team> findAllByOrderByNameAsc();
}
