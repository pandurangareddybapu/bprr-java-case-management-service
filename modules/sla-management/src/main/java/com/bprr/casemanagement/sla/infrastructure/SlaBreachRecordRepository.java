package com.bprr.casemanagement.sla.infrastructure;

import com.bprr.casemanagement.sla.domain.SlaBreachRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;

public interface SlaBreachRecordRepository extends JpaRepository<SlaBreachRecord, Long> {

    @Query("""
            select b from SlaBreachRecord b
            where (:caseId is null or b.caseId = :caseId)
              and b.detectedAt >= :from and b.detectedAt < :to""")
    Page<SlaBreachRecord> search(Long caseId, Instant from, Instant to, Pageable pageable);

    long countByDetectedAtGreaterThanEqual(Instant since);
}
