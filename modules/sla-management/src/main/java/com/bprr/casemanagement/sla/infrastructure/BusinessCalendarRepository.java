package com.bprr.casemanagement.sla.infrastructure;

import com.bprr.casemanagement.sla.domain.BusinessCalendar;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BusinessCalendarRepository extends JpaRepository<BusinessCalendar, Long> {

    List<BusinessCalendar> findAllByOrderByNameAsc();

    Optional<BusinessCalendar> findByName(String name);
}
