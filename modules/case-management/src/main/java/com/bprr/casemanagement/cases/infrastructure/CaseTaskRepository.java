package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.CaseTask;
import com.bprr.casemanagement.cases.domain.TaskStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CaseTaskRepository extends JpaRepository<CaseTask, Long> {

    List<CaseTask> findByCaseFileIdOrderByCreatedAtAscIdAsc(Long caseId);

    Optional<CaseTask> findByIdAndCaseFileId(Long id, Long caseId);

    boolean existsByCaseFileIdAndAssignee(Long caseId, String assignee);

    long countByCaseFileIdAndStatusIn(Long caseId, Collection<TaskStatus> statuses);

    @EntityGraph(attributePaths = "caseFile")
    List<CaseTask> findByAssigneeAndStatusInOrderByDueAtAsc(String assignee, Collection<TaskStatus> statuses);
}
