package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.application.CaseSearchCriteria;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds a dynamic query from the optional search filters. */
public final class CaseSpecifications {

    private static final List<CaseStatus> CLOSED_STATUSES = List.of(CaseStatus.RESOLVED, CaseStatus.CLOSED);

    private CaseSpecifications() {
    }

    public static Specification<CaseFile> matching(CaseSearchCriteria criteria, Instant now) {
        return (root, query, cb) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (criteria.status() != null) {
                predicates.add(cb.equal(root.get("status"), criteria.status()));
            }
            if (criteria.priority() != null) {
                predicates.add(cb.equal(root.get("priority"), criteria.priority()));
            }
            if (criteria.severity() != null) {
                predicates.add(cb.equal(root.get("severity"), criteria.severity()));
            }
            if (criteria.category() != null && !criteria.category().isBlank()) {
                predicates.add(cb.equal(root.get("categoryCode"), criteria.category().toUpperCase(Locale.ROOT)));
            }
            if (criteria.teamId() != null) {
                predicates.add(cb.equal(root.get("teamId"), criteria.teamId()));
            }
            if (criteria.type() != null) {
                predicates.add(cb.equal(root.get("type"), criteria.type()));
            }
            if (criteria.assignee() != null && !criteria.assignee().isBlank()) {
                predicates.add(cb.equal(root.get("assignee"), criteria.assignee()));
            }
            if (criteria.text() != null && !criteria.text().isBlank()) {
                var pattern = "%" + criteria.text().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern),
                        cb.like(cb.lower(root.get("caseNumber")), pattern)));
            }
            if (Boolean.TRUE.equals(criteria.overdue())) {
                predicates.add(cb.lessThan(root.get("dueAt"), now));
                predicates.add(cb.not(root.get("status").in(CLOSED_STATUSES)));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }
}
