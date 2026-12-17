package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.CaseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CaseAssignmentRepository extends JpaRepository<CaseAssignment, Long> {

    List<CaseAssignment> findByCaseIdOrderByCreatedAtAscIdAsc(Long caseId);
}
