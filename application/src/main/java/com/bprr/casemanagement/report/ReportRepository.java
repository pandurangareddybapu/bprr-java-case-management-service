package com.bprr.casemanagement.report;

import com.bprr.casemanagement.cases.domain.CaseFile;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.Instant;
import java.util.List;

/** Aggregate queries for reports. Each returns rows of {@code Object[]} (group key, counts...). */
public interface ReportRepository extends Repository<CaseFile, Long> {

    String OPEN = "c.status not in (com.bprr.casemanagement.cases.api.CaseStatus.RESOLVED, "
            + "com.bprr.casemanagement.cases.api.CaseStatus.CLOSED)";

    @Query("select c.status, count(c) from CaseFile c group by c.status")
    List<Object[]> countByStatus();

    @Query("select c.priority, count(c) from CaseFile c where " + OPEN + " group by c.priority")
    List<Object[]> countOpenByPriority();

    @Query("select c.type, count(c) from CaseFile c group by c.type")
    List<Object[]> countByType();

    @Query("select count(c) from CaseFile c where " + OPEN + " and c.assignee is null")
    long countUnassignedOpen();

    @Query("select count(c) from CaseFile c where " + OPEN + " and c.dueAt < :now")
    long countOverdueOpen(Instant now);

    @Query("select count(c) from CaseFile c where " + OPEN + " and c.escalatedAt is not null")
    long countEscalatedOpen();

    /** For each resolved case: created, resolved and due times. */
    @Query("select c.createdAt, c.resolvedAt, c.dueAt from CaseFile c where c.resolvedAt is not null")
    List<Object[]> resolutionTimes();

    /** Per assignee: open cases and how many of them are overdue. */
    @Query("select c.assignee, count(c), sum(case when c.dueAt < :now then 1 else 0 end) from CaseFile c"
            + " where c.assignee is not null and " + OPEN + " group by c.assignee")
    List<Object[]> openCasesByAssignee(Instant now);

    @Query("""
            select t.assignee, count(t) from CaseTask t
            where t.assignee is not null
              and t.status in (com.bprr.casemanagement.cases.domain.TaskStatus.OPEN,
                               com.bprr.casemanagement.cases.domain.TaskStatus.IN_PROGRESS)
            group by t.assignee""")
    List<Object[]> openTasksByAssignee();
}
