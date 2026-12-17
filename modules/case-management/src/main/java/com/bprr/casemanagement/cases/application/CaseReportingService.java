package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseReportFilter;
import com.bprr.casemanagement.cases.api.CaseReportingApi;
import com.bprr.casemanagement.cases.api.CaseReports.DailyCounts;
import com.bprr.casemanagement.cases.api.CaseReports.Overview;
import com.bprr.casemanagement.cases.api.CaseReports.TeamWorkload;
import com.bprr.casemanagement.cases.api.CaseReports.UserWorkload;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.cases.domain.Team;
import com.bprr.casemanagement.cases.infrastructure.CaseReportQueries;
import com.bprr.casemanagement.cases.infrastructure.TeamRepository;
import com.bprr.casemanagement.shared.BusinessRuleException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static com.bprr.casemanagement.cases.infrastructure.CaseReportQueries.OPEN;
import static com.bprr.casemanagement.cases.infrastructure.CaseReportQueries.now;

/**
 * Implementation of {@link CaseReportingApi}. Counts run in the database. The average resolution time
 * is computed here, because date arithmetic is not portable across databases in JPQL.
 */
@Service
@Transactional(readOnly = true)
class CaseReportingService implements CaseReportingApi {

    private static final String OVERDUE = "c.dueAt is not null and c.dueAt < :now";

    private final CaseReportQueries queries;
    private final TeamRepository teams;
    private final Clock clock;

    CaseReportingService(CaseReportQueries queries, TeamRepository teams, Clock clock) {
        this.queries = queries;
        this.teams = teams;
        this.clock = clock;
    }

    @Override
    public Overview overview(CaseReportFilter filter) {
        Instant now = Instant.now(clock);
        long total = queries.count(filter, null, Map.of());
        long open = queries.count(filter, OPEN, Map.of());
        long unassigned = queries.count(filter, OPEN + " and c.assignee is null", Map.of());
        long overdue = queries.count(filter, OPEN + " and " + OVERDUE, now(now));
        long escalated = queries.count(filter, OPEN + " and c.escalatedAt is not null", Map.of());
        List<Object[]> resolved = queries.rows("c.createdAt, c.resolvedAt, c.dueAt", filter,
                "c.resolvedAt is not null", null, Map.of());
        Double withinDue = null;
        Double averageHours = null;
        if (!resolved.isEmpty()) {
            long onTime = 0;
            long withDue = 0;
            long seconds = 0;
            for (Object[] row : resolved) {
                Instant created = (Instant) row[0];
                Instant resolvedAt = (Instant) row[1];
                Instant due = (Instant) row[2];
                if (due != null) {
                    withDue++;
                    if (!resolvedAt.isAfter(due)) {
                        onTime++;
                    }
                }
                seconds += Duration.between(created, resolvedAt).toSeconds();
            }
            withinDue = withDue == 0 ? null : round(100.0 * onTime / withDue);
            averageHours = round(seconds / 3600.0 / resolved.size());
        }
        return new Overview(total, open, unassigned, overdue, escalated, resolved.size(), withinDue, averageHours);
    }

    @Override
    public Map<CaseStatus, Long> countByStatus(CaseReportFilter filter) {
        return enumCounts(CaseStatus.class, queries.rows("c.status, count(c)", filter, null, "c.status", Map.of()));
    }

    @Override
    public Map<CasePriority, Long> countByPriority(CaseReportFilter filter) {
        return enumCounts(CasePriority.class, queries.rows("c.priority, count(c)", filter, null, "c.priority", Map.of()));
    }

    @Override
    public Map<CaseSeverity, Long> countBySeverity(CaseReportFilter filter) {
        return enumCounts(CaseSeverity.class, queries.rows("c.severity, count(c)", filter, null, "c.severity", Map.of()));
    }

    @Override
    public Map<CaseType, Long> countByType(CaseReportFilter filter) {
        return enumCounts(CaseType.class, queries.rows("c.type, count(c)", filter, null, "c.type", Map.of()));
    }

    @Override
    public Map<String, Long> countByCategory(CaseReportFilter filter) {
        Map<String, Long> result = new TreeMap<>();
        for (Object[] row : queries.rows("c.categoryCode, count(c)", filter, null, "c.categoryCode", Map.of())) {
            result.merge(row[0] == null ? "NONE" : (String) row[0], toLong(row[1]), Long::sum);
        }
        return result;
    }

    @Override
    public List<DailyCounts> dailyCounts(CaseReportFilter filter) {
        if (filter.from() == null || filter.to() == null || !filter.from().isBefore(filter.to())) {
            throw new BusinessRuleException("A trend needs a period: from must be before to.");
        }
        if (Duration.between(filter.from(), filter.to()).toDays() > 3 * 366) {
            throw new BusinessRuleException("A trend period may be at most 3 years.");
        }
        Map<LocalDate, long[]> days = new TreeMap<>();
        String[] fields = {"createdAt", "resolvedAt", "closedAt"};
        for (int i = 0; i < fields.length; i++) {
            for (Object[] row : queries.perDay(fields[i], filter)) {
                days.computeIfAbsent((LocalDate) row[0], d -> new long[3])[i] = toLong(row[1]);
            }
        }
        return days.entrySet().stream()
                .map(e -> new DailyCounts(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]))
                .toList();
    }

    @Override
    public List<UserWorkload> workloadByUser(CaseReportFilter filter) {
        Instant now = Instant.now(clock);
        Map<String, long[]> byUser = new HashMap<>();
        for (Object[] row : queries.rows("c.assignee, count(c), "
                        + "sum(case when " + OVERDUE + " then 1 else 0 end), "
                        + "sum(case when c.escalatedAt is not null then 1 else 0 end)",
                filter, OPEN + " and c.assignee is not null", "c.assignee", now(now))) {
            byUser.put((String) row[0], new long[]{toLong(row[1]), toLong(row[2]), toLong(row[3])});
        }
        Map<String, Long> tasks = new HashMap<>();
        for (Object[] row : queries.openTasksByAssignee(filter)) {
            tasks.put((String) row[0], toLong(row[1]));
        }
        var users = new HashSet<>(byUser.keySet());
        if (filter.assignee() == null) {
            users.addAll(tasks.keySet());
        }
        return users.stream()
                .map(u -> {
                    long[] c = byUser.getOrDefault(u, new long[3]);
                    return new UserWorkload(u, c[0], c[1], c[2], tasks.getOrDefault(u, 0L));
                })
                .sorted(Comparator.comparingLong(UserWorkload::openCases).reversed()
                        .thenComparing(UserWorkload::assignee))
                .toList();
    }

    @Override
    public List<TeamWorkload> workloadByTeam(CaseReportFilter filter) {
        Instant now = Instant.now(clock);
        Map<Long, String> names = teams.findAll().stream().collect(Collectors.toMap(Team::getId, Team::getName));
        return queries.rows("c.teamId, count(c), "
                                + "sum(case when c.assignee is null then 1 else 0 end), "
                                + "sum(case when " + OVERDUE + " then 1 else 0 end), "
                                + "sum(case when c.escalatedAt is not null then 1 else 0 end)",
                        filter, OPEN + " and c.teamId is not null", "c.teamId", now(now)).stream()
                .map(r -> new TeamWorkload((Long) r[0], names.get((Long) r[0]), toLong(r[1]), toLong(r[2]),
                        toLong(r[3]), toLong(r[4])))
                .sorted(Comparator.comparingLong(TeamWorkload::openCases).reversed()
                        .thenComparing(TeamWorkload::teamId))
                .toList();
    }

    /** Every enum constant appears, with 0 when there are no rows for it. */
    private static <E extends Enum<E>> Map<E, Long> enumCounts(Class<E> type, List<Object[]> rows) {
        Map<E, Long> map = new EnumMap<>(type);
        for (E constant : type.getEnumConstants()) {
            map.put(constant, 0L);
        }
        rows.forEach(row -> map.put(type.cast(row[0]), toLong(row[1])));
        return map;
    }

    private static long toLong(Object value) {
        return value == null ? 0 : ((Number) value).longValue();
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
