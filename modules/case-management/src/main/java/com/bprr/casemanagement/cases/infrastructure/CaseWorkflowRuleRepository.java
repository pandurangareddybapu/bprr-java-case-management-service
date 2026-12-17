package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.cases.domain.CaseWorkflowRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CaseWorkflowRuleRepository extends JpaRepository<CaseWorkflowRule, Long> {

    Optional<CaseWorkflowRule> findByCaseType(CaseType caseType);
}
