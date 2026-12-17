package com.bprr.casemanagement.sla.infrastructure;

import com.bprr.casemanagement.sla.domain.SlaMonitoringRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SlaMonitoringRunRepository extends JpaRepository<SlaMonitoringRun, Long> {

    Page<SlaMonitoringRun> findAllByOrderByStartedAtDesc(Pageable pageable);
}
