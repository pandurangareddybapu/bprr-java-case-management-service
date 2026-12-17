package com.bprr.casemanagement.repository;

import com.bprr.casemanagement.domain.CaseFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CaseRepository extends JpaRepository<CaseFile, Long>, JpaSpecificationExecutor<CaseFile> {

    Optional<CaseFile> findByCaseNumber(String caseNumber);

    /** Next value of the database sequence used to build human-readable case numbers. */
    @Query(value = "select nextval('case_number_seq')", nativeQuery = true)
    long nextCaseNumber();

    /** Open cases whose due date has passed and that have not been escalated yet. */
    @Query("""
            select c from CaseFile c
            where c.dueAt < :now and c.escalatedAt is null
              and c.status not in (com.bprr.casemanagement.domain.CaseStatus.RESOLVED,
                                   com.bprr.casemanagement.domain.CaseStatus.CLOSED)
            order by c.dueAt""")
    List<CaseFile> findOverdueNotEscalated(Instant now);
}
