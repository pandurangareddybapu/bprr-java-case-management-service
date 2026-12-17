package com.bprr.casemanagement.repository;

import com.bprr.casemanagement.domain.CaseFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface CaseRepository extends JpaRepository<CaseFile, Long>, JpaSpecificationExecutor<CaseFile> {

    Optional<CaseFile> findByCaseNumber(String caseNumber);

    /** Next value of the database sequence used to build human-readable case numbers. */
    @Query(value = "select nextval('case_number_seq')", nativeQuery = true)
    long nextCaseNumber();
}
