package com.bprr.casemanagement.sla.infrastructure;

import com.bprr.casemanagement.sla.domain.SlaPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, Long> {

    List<SlaPolicy> findAllByOrderByIdAsc();

    List<SlaPolicy> findByActiveTrue();

    Optional<SlaPolicy> findByName(String name);

    boolean existsByCalendarId(Long calendarId);
}
