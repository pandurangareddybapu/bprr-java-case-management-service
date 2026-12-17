package com.bprr.casemanagement.documents.infrastructure;

import com.bprr.casemanagement.documents.domain.DocumentAccess;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentAccessRepository extends JpaRepository<DocumentAccess, Long> {

    Page<DocumentAccess> findByDocumentId(Long documentId, Pageable pageable);
}
