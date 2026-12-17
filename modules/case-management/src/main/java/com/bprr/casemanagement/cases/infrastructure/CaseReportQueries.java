package com.bprr.casemanagement.cases.infrastructure;

import com.bprr.casemanagement.cases.api.CaseReportFilter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregate queries for reports, built from a {@link CaseReportFilter}. Values are always bound as
 * parameters; only fixed, known column names are put into the query text.
 */
@Repository
public class CaseReportQueries {

    public static final String OPEN = "c.status not in (com.bprr.casemanagement.cases.api.CaseStatus.RESOLVED, "
            + "com.bprr.casemanagement.cases.api.CaseStatus.CLOSED)";

    @PersistenceContext
    private EntityManager em;

    /** {@code select <select> from CaseFile c where <filter> [and <extra>] [group by <groupBy>]}. */
    public List<Object[]> rows(String select, CaseReportFilter filter, String extra, String groupBy,
                               Map<String, Object> extraParams) {
        var where = new Where(filter, "createdAt");
        if (extra != null) {
            where.and(extra);
        }
        String jpql = "select " + select + " from CaseFile c" + where.clause()
                + (groupBy == null ? "" : " group by " + groupBy);
        TypedQuery<Object[]> query = em.createQuery(jpql, Object[].class);
        where.params.forEach(query::setParameter);
        extraParams.forEach(query::setParameter);
        return query.getResultList();
    }

    public long count(CaseReportFilter filter, String extra, Map<String, Object> extraParams) {
        var where = new Where(filter, "createdAt");
        if (extra != null) {
            where.and(extra);
        }
        var query = em.createQuery("select count(c) from CaseFile c" + where.clause(), Long.class);
        where.params.forEach(query::setParameter);
        extraParams.forEach(query::setParameter);
        return query.getSingleResult();
    }

    /**
     * Counts per day of {@code dateField} (createdAt, resolvedAt or closedAt) inside the filter's period.
     * The other filters apply to the cases.
     */
    public List<Object[]> perDay(String dateField, CaseReportFilter filter) {
        var where = new Where(filter, dateField);
        where.and("c." + dateField + " is not null");
        String day = "cast(c." + dateField + " as LocalDate)";
        var query = em.createQuery("select " + day + ", count(c) from CaseFile c" + where.clause()
                + " group by " + day + " order by " + day, Object[].class);
        where.params.forEach(query::setParameter);
        return query.getResultList();
    }

    /** Open tasks per assignee, of the cases matching the filter. */
    public List<Object[]> openTasksByAssignee(CaseReportFilter filter) {
        var where = new Where(filter, "createdAt");
        where.and("t.assignee is not null");
        where.and("t.status in (com.bprr.casemanagement.cases.domain.TaskStatus.OPEN, "
                + "com.bprr.casemanagement.cases.domain.TaskStatus.IN_PROGRESS)");
        var query = em.createQuery("select t.assignee, count(t) from CaseTask t join t.caseFile c" + where.clause()
                + " group by t.assignee", Object[].class);
        where.params.forEach(query::setParameter);
        return query.getResultList();
    }

    private static final class Where {
        private final StringBuilder sql = new StringBuilder();
        private final Map<String, Object> params = new HashMap<>();

        Where(CaseReportFilter f, String periodField) {
            if (f.from() != null) {
                and("c." + periodField + " >= :from");
                params.put("from", f.from());
            }
            if (f.to() != null) {
                and("c." + periodField + " < :to");
                params.put("to", f.to());
            }
            bind("c.status = :status", "status", f.status());
            bind("c.priority = :priority", "priority", f.priority());
            bind("c.severity = :severity", "severity", f.severity());
            bind("c.type = :type", "type", f.type());
            bind("c.categoryCode = :category", "category",
                    f.category() == null ? null : f.category().trim().toUpperCase(java.util.Locale.ROOT));
            bind("c.assignee = :assignee", "assignee", f.assignee());
            bind("c.teamId = :teamId", "teamId", f.teamId());
            if (Boolean.TRUE.equals(f.openOnly())) {
                and(OPEN);
            }
        }

        void bind(String condition, String name, Object value) {
            if (value != null) {
                and(condition);
                params.put(name, value);
            }
        }

        void and(String condition) {
            sql.append(sql.isEmpty() ? " where " : " and ").append(condition);
        }

        String clause() {
            return sql.toString();
        }
    }

    public static Map<String, Object> now(Instant now) {
        return Map.of("now", now);
    }
}
