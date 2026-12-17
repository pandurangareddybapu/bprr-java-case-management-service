package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.CaseParty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CasePartyRepository extends JpaRepository<CaseParty, Long> {

    List<CaseParty> findByCaseFileIdOrderByIdAsc(Long caseId);

    Optional<CaseParty> findByIdAndCaseFileId(Long id, Long caseId);
}
