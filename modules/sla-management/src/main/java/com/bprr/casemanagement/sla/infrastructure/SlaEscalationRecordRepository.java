package com.bprr.casemanagement.sla.infrastructure;

import com.bprr.casemanagement.sla.domain.SlaEscalationRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;

public interface SlaEscalationRecordRepository extends JpaRepository<SlaEscalationRecord, Long> {

    @Query("""
            select e from SlaEscalationRecord e
            where (:caseId is null or e.caseId = :caseId)
              and e.escalatedAt >= :from and e.escalatedAt < :to""")
    Page<SlaEscalationRecord> search(Long caseId, Instant from, Instant to, Pageable pageable);
}
