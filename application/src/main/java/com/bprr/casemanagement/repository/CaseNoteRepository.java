package com.bprr.casemanagement.repository;

import com.bprr.casemanagement.domain.CaseNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CaseNoteRepository extends JpaRepository<CaseNote, Long> {

    List<CaseNote> findByCaseFileIdOrderByCreatedAtAsc(Long caseId);
}
