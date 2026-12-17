package com.bprr.casemanagement.repository;

import com.bprr.casemanagement.domain.CaseDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CaseDocumentRepository extends JpaRepository<CaseDocument, Long> {

    List<CaseDocument> findByCaseFileIdOrderByCreatedAtAscIdAsc(Long caseId);

    Optional<CaseDocument> findByIdAndCaseFileId(Long id, Long caseId);
}
