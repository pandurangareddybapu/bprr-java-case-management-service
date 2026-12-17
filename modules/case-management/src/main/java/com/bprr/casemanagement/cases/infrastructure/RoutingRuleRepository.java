package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.RoutingRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoutingRuleRepository extends JpaRepository<RoutingRule, Long> {

    List<RoutingRule> findAllByOrderByRuleOrderAscIdAsc();

    List<RoutingRule> findByActiveTrueOrderByRuleOrderAscIdAsc();
}
