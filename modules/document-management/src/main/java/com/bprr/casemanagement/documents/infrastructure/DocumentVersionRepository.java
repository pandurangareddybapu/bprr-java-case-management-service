package com.bprr.casemanagement.documents.infrastructure;

import com.bprr.casemanagement.documents.domain.DocumentVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DocumentVersionRepository extends JpaRepository<DocumentVersion, Long> {

    List<DocumentVersion> findByDocumentIdOrderByVersionNumberDesc(Long documentId);

    Optional<DocumentVersion> findByDocumentIdAndVersionNumber(Long documentId, int versionNumber);

    List<DocumentVersion> findByDocumentIdIn(Collection<Long> documentIds);
}
