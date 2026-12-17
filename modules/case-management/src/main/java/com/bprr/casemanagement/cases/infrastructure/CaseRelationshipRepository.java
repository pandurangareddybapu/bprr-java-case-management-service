package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.CaseRelationship;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CaseRelationshipRepository extends JpaRepository<CaseRelationship, Long> {

    Optional<CaseRelationship> findByChildCaseId(Long childCaseId);

    List<CaseRelationship> findByChildCaseIdIn(Collection<Long> childCaseIds);

    @Query("select r.childCaseId from CaseRelationship r where r.parentCaseId = :parentCaseId order by r.childCaseId")
    List<Long> findChildIds(Long parentCaseId);

    @Query("select r.childCaseId from CaseRelationship r where r.parentCaseId in :parentCaseIds")
    List<Long> findChildIdsOfAny(Collection<Long> parentCaseIds);
}
