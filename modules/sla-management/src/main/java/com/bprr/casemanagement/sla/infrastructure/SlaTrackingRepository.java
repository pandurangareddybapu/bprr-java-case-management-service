package com.bprr.casemanagement.sla.infrastructure;

import com.bprr.casemanagement.sla.api.SlaKind;
import com.bprr.casemanagement.sla.domain.SlaTracking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface SlaTrackingRepository extends JpaRepository<SlaTracking, Long> {

    List<SlaTracking> findByCaseId(Long caseId);

    List<SlaTracking> findByCaseIdIn(Collection<Long> caseIds);

    boolean existsByPolicyId(Long policyId);

    /** Clocks the monitor has to look at: open and not paused. */
    @Query("select t.id from SlaTracking t where t.metAt is null and t.pausedSince is null order by t.deadline")
    List<Long> findRunningIds();

    long countByKindAndMetAtIsNullAndPausedSinceIsNull(SlaKind kind);

    long countByKindAndMetAtIsNullAndPausedSinceIsNotNull(SlaKind kind);

    long countByKindAndMetAtIsNullAndBreachedAtIsNotNull(SlaKind kind);

    @Query("""
            select count(t) from SlaTracking t
            where t.kind = :kind and t.metAt is null and t.breachedAt is null and t.escalationLevel > 0""")
    long countApproaching(SlaKind kind);

    long countByKindAndMetAtIsNotNullAndMetAtGreaterThanEqual(SlaKind kind, Instant since);

    long countByKindAndMetAtIsNotNullAndMetAtGreaterThanEqualAndBreachedAtIsNull(SlaKind kind, Instant since);

    /** Open clocks due before {@code until}, soonest first. */
    @Query("""
            select t from SlaTracking t
            where t.metAt is null and t.pausedSince is null and t.breachedAt is null and t.deadline < :until
            order by t.deadline""")
    List<SlaTracking> findDueBefore(Instant until, org.springframework.data.domain.Pageable pageable);
}
