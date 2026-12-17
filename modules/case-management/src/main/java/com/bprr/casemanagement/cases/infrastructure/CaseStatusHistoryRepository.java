package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.CaseStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CaseStatusHistoryRepository extends JpaRepository<CaseStatusHistory, Long> {

    List<CaseStatusHistory> findByCaseIdOrderByCreatedAtAscIdAsc(Long caseId);
}
