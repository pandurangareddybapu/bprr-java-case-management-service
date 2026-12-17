package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.CaseCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CaseCategoryRepository extends JpaRepository<CaseCategory, Long> {

    Optional<CaseCategory> findByCode(String code);

    List<CaseCategory> findAllByOrderByCodeAsc();
}
