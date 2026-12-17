package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.domain.CaseFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CaseRepository extends JpaRepository<CaseFile, Long>, JpaSpecificationExecutor<CaseFile> {

    Optional<CaseFile> findByCaseNumber(String caseNumber);

    long countByIdInAndStatusNotIn(Collection<Long> ids, Collection<CaseStatus> statuses);

    /** Next value of the database sequence used to build human-readable case numbers. */
    @Query(value = "select nextval('case_number_seq')", nativeQuery = true)
    long nextCaseNumber();

    /** Open cases per assignee, for the given users (used to balance automatic assignment). */
    @Query("""
            select c.assignee, count(c) from CaseFile c
            where c.assignee in :usernames
              and c.status not in (com.bprr.casemanagement.cases.api.CaseStatus.RESOLVED,
                                   com.bprr.casemanagement.cases.api.CaseStatus.CLOSED)
            group by c.assignee""")
    List<Object[]> countOpenCasesByAssignee(Collection<String> usernames);

    /** Open cases whose due date has passed and that have not been escalated yet. */
    @Query("""
            select c from CaseFile c
            where c.dueAt < :now and c.escalatedAt is null
              and c.status not in (com.bprr.casemanagement.cases.api.CaseStatus.RESOLVED,
                                   com.bprr.casemanagement.cases.api.CaseStatus.CLOSED)
            order by c.dueAt""")
    List<CaseFile> findOverdueNotEscalated(Instant now);
}
