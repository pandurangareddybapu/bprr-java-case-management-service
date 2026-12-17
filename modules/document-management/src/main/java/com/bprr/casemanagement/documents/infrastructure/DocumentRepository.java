package com.bprr.casemanagement.documents.infrastructure;

import com.bprr.casemanagement.documents.api.DocumentStatus;
import com.bprr.casemanagement.documents.domain.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByCaseIdAndStatusNotOrderByCreatedAtAscIdAsc(Long caseId, DocumentStatus status);

    long countByCaseIdAndStatusNot(Long caseId, DocumentStatus status);

    /** The case's not-deleted document with this name, if any (names compare case-insensitively). */
    @Query("""
            select d from Document d
            where d.caseId = :caseId and lower(d.fileName) = lower(:fileName)
              and d.status <> com.bprr.casemanagement.documents.api.DocumentStatus.DELETED""")
    Optional<Document> findCurrentByName(Long caseId, String fileName);
}
