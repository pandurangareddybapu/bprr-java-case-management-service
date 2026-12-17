package com.bprr.casemanagement.sla.application;

import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.sla.api.SlaKind;
import com.bprr.casemanagement.sla.api.SlaReportFilter;
import com.bprr.casemanagement.sla.api.SlaReportingApi;
import com.bprr.casemanagement.sla.api.SlaReports.DailyBreaches;
import com.bprr.casemanagement.sla.api.SlaReports.KindSummary;
import com.bprr.casemanagement.sla.api.SlaReports.UpcomingDeadline;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Implementation of {@link SlaReportingApi}: aggregate queries over the SLA module's own tables. */
@Service
@Transactional(readOnly = true)
class SlaReportingService implements SlaReportingApi {

    @PersistenceContext
    private EntityManager em;

    private final Clock clock;

    SlaReportingService(Clock clock) {
        this.clock = clock;
    }

    @Override
    public List<KindSummary> summary(SlaReportFilter filter) {
        List<KindSummary> result = new ArrayList<>();
        for (SlaKind kind : SlaKind.values()) {
            var met = new Where(filter, true).and("t.kind = :kind", "kind", kind).and("t.metAt is not null", null, null);
            if (filter.from() != null) {
                met.and("t.metAt >= :from", "from", filter.from());
            }
            if (filter.to() != null) {
                met.and("t.metAt < :to", "to", filter.to());
            }
            List<Object[]> metRows = query("select t.startedAt, t.metAt, t.pausedSeconds, t.breachedAt from SlaTracking t",
                    met);
            long onTime = metRows.stream().filter(r -> r[3] == null).count();
            Double average = null;
            if (!metRows.isEmpty()) {
                long seconds = 0;
                for (Object[] r : metRows) {
                    seconds += Math.max(0, Duration.between((Instant) r[0], (Instant) r[1]).toSeconds() - (Long) r[2]);
                }
                average = round(seconds / 3600.0 / metRows.size());
            }
            var open = new Where(filter, true).and("t.kind = :kind", "kind", kind).and("t.metAt is null", null, null);
            Instant now = Instant.now(clock);
            long running = count(open.copy().and("t.pausedSince is null and t.breachedAt is null and t.deadline >= :now",
                    "now", now));
            long paused = count(open.copy().and("t.pausedSince is not null", null, null));
            long breachedOpen = count(open.copy().and("(t.breachedAt is not null or (t.pausedSince is null and "
                    + "t.deadline < :now))", "now", now));
            long approaching = count(open.copy().and("t.breachedAt is null and t.escalationLevel > 0", null, null));
            result.add(new KindSummary(kind, metRows.size(), onTime,
                    metRows.isEmpty() ? null : round(100.0 * onTime / metRows.size()), average,
                    breaches(filter, kind), running, paused, breachedOpen, approaching));
        }
        return result;
    }

    @Override
    public List<DailyBreaches> dailyBreaches(SlaReportFilter filter) {
        if (filter.from() == null || filter.to() == null || !filter.from().isBefore(filter.to())) {
            throw new BusinessRuleException("A trend needs a period: from must be before to.");
        }
        var where = new Where(filter, true).and("b.detectedAt >= :from", "from", filter.from())
                .and("b.detectedAt < :to", "to", filter.to());
        String day = "cast(b.detectedAt as LocalDate)";
        return query("select " + day + ", b.kind, count(b) from SlaBreachRecord b, SlaTracking t", where.and(
                        "b.trackingId = t.id", null, null), " group by " + day + ", b.kind order by " + day).stream()
                .map(r -> new DailyBreaches((LocalDate) r[0], (SlaKind) r[1], ((Number) r[2]).longValue()))
                .toList();
    }

    @Override
    public List<UpcomingDeadline> upcoming(SlaReportFilter filter, Duration within, int limit) {
        Instant now = Instant.now(clock);
        var where = new Where(filter, true).and("t.metAt is null and t.pausedSince is null and t.breachedAt is null",
                        null, null).and("t.deadline >= :now", "now", now)
                .and("t.deadline < :until", "until", now.plus(within));
        var q = em.createQuery("select t from com.bprr.casemanagement.sla.domain.SlaTracking t" + where.clause()
                + " order by t.deadline", com.bprr.casemanagement.sla.domain.SlaTracking.class).setMaxResults(limit);
        where.params.forEach(q::setParameter);
        return q.getResultList().stream()
                .map(t -> new UpcomingDeadline(CaseId.of(t.getCaseId()), t.getCaseNumber(), t.getKind(), t.getDeadline(),
                        t.getEscalationLevel()))
                .toList();
    }

    private long breaches(SlaReportFilter filter, SlaKind kind) {
        var where = new Where(filter, true).and("b.trackingId = t.id", null, null).and("b.kind = :kind", "kind", kind);
        if (filter.from() != null) {
            where.and("b.detectedAt >= :from", "from", filter.from());
        }
        if (filter.to() != null) {
            where.and("b.detectedAt < :to", "to", filter.to());
        }
        var q = em.createQuery("select count(b) from SlaBreachRecord b, SlaTracking t" + where.clause(), Long.class);
        where.params.forEach(q::setParameter);
        return q.getSingleResult();
    }

    private long count(Where where) {
        var q = em.createQuery("select count(t) from SlaTracking t" + where.clause(), Long.class);
        where.params.forEach(q::setParameter);
        return q.getSingleResult();
    }

    private List<Object[]> query(String select, Where where) {
        return query(select, where, "");
    }

    private List<Object[]> query(String select, Where where, String tail) {
        TypedQuery<Object[]> q = em.createQuery(select + where.clause() + tail, Object[].class);
        where.params.forEach(q::setParameter);
        return q.getResultList();
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }

    /** A where clause on the tracking alias {@code t}; values are always bound as parameters. */
    private static final class Where {
        private final StringBuilder sql = new StringBuilder();
        private final Map<String, Object> params = new HashMap<>();

        private Where() {
        }

        Where(SlaReportFilter f, boolean attributes) {
            if (attributes) {
                and("t.caseType = :caseType", "caseType", upper(f.caseType()));
                and("t.priority = :priority", "priority", upper(f.priority()));
                and("t.severity = :severity", "severity", upper(f.severity()));
                and("t.categoryCode = :category", "category", upper(f.category()));
            }
        }

        /** Adds a condition; with a parameter name, only when the value is set. */
        Where and(String condition, String name, Object value) {
            if (name != null && value == null) {
                return this;
            }
            sql.append(sql.isEmpty() ? " where " : " and ").append(condition);
            if (name != null) {
                params.put(name, value);
            }
            return this;
        }

        Where copy() {
            var copy = new Where();
            copy.sql.append(sql);
            copy.params.putAll(params);
            return copy;
        }

        String clause() {
            return sql.toString();
        }

        private static String upper(String value) {
            return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
        }
    }
}
