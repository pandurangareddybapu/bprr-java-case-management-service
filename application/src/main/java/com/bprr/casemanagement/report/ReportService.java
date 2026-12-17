package com.bprr.casemanagement.report;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.report.ReportDtos.AssigneeWorkload;
import com.bprr.casemanagement.report.ReportDtos.Summary;
import com.bprr.casemanagement.report.ReportDtos.Workload;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * Dashboard figures. Counts are computed in the database; resolution time is averaged in Java
 * because date arithmetic is not portable across databases in JPQL. If the number of resolved
 * cases grows very large, move that part to a native query or a reporting table.
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reports;
    private final Clock clock;

    public ReportService(ReportRepository reports, Clock clock) {
        this.reports = reports;
        this.clock = clock;
    }

    public Summary summary() {
        Instant now = Instant.now(clock);
        Map<CaseStatus, Long> byStatus = toEnumMap(CaseStatus.class, reports.countByStatus());
        Map<CasePriority, Long> openByPriority = toEnumMap(CasePriority.class, reports.countOpenByPriority());
        Map<CaseType, Long> byType = toEnumMap(CaseType.class, reports.countByType());

        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long open = byStatus.entrySet().stream().filter(e -> e.getKey().isOpen())
                .mapToLong(Map.Entry::getValue).sum();

        List<Object[]> resolved = reports.resolutionTimes();
        Double withinSlaPercent = null;
        Double averageHours = null;
        if (!resolved.isEmpty()) {
            long withinSla = 0;
            long totalSeconds = 0;
            for (Object[] row : resolved) {
                Instant created = (Instant) row[0];
                Instant resolvedAt = (Instant) row[1];
                Instant due = (Instant) row[2];
                if (!resolvedAt.isAfter(due)) {
                    withinSla++;
                }
                totalSeconds += Duration.between(created, resolvedAt).toSeconds();
            }
            withinSlaPercent = round(100.0 * withinSla / resolved.size());
            averageHours = round(totalSeconds / 3600.0 / resolved.size());
        }

        return new Summary(now, total, open, reports.countUnassignedOpen(), reports.countOverdueOpen(now),
                reports.countEscalatedOpen(), byStatus, openByPriority, byType, resolved.size(),
                withinSlaPercent, averageHours);
    }

    public Workload workload() {
        Instant now = Instant.now(clock);
        Map<String, long[]> cases = new HashMap<>();
        for (Object[] row : reports.openCasesByAssignee(now)) {
            cases.put((String) row[0], new long[]{toLong(row[1]), toLong(row[2])});
        }
        Map<String, Long> tasks = new HashMap<>();
        for (Object[] row : reports.openTasksByAssignee()) {
            tasks.put((String) row[0], toLong(row[1]));
        }
        var assignees = new HashSet<>(cases.keySet());
        assignees.addAll(tasks.keySet());

        List<AssigneeWorkload> rows = assignees.stream()
                .map(a -> {
                    long[] c = cases.getOrDefault(a, new long[]{0, 0});
                    return new AssigneeWorkload(a, c[0], c[1], tasks.getOrDefault(a, 0L));
                })
                .sorted(Comparator.comparingLong(AssigneeWorkload::openCases).reversed()
                        .thenComparing(AssigneeWorkload::assignee))
                .toList();
        return new Workload(now, reports.countUnassignedOpen(), rows);
    }

    /** Every enum constant appears in the map, with 0 when there are no rows for it. */
    private static <E extends Enum<E>> Map<E, Long> toEnumMap(Class<E> type, List<Object[]> rows) {
        Map<E, Long> map = new EnumMap<>(type);
        for (E constant : type.getEnumConstants()) {
            map.put(constant, 0L);
        }
        for (Object[] row : rows) {
            map.put(type.cast(row[0]), toLong(row[1]));
        }
        return map;
    }

    private static long toLong(Object value) {
        return value == null ? 0 : ((Number) value).longValue();
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
