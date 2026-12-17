package com.bprr.casemanagement.admin.application;

import com.bprr.casemanagement.admin.application.AdminViews.BreakdownSummary;
import com.bprr.casemanagement.admin.application.AdminViews.CaseTrend;
import com.bprr.casemanagement.admin.application.AdminViews.CaseTrendPoint;
import com.bprr.casemanagement.admin.application.AdminViews.Dashboard;
import com.bprr.casemanagement.admin.application.AdminViews.PrioritySummary;
import com.bprr.casemanagement.admin.application.AdminViews.SlaBreachPoint;
import com.bprr.casemanagement.admin.application.AdminViews.SlaBreachTrend;
import com.bprr.casemanagement.admin.application.AdminViews.SlaSummary;
import com.bprr.casemanagement.admin.application.AdminViews.StatusSummary;
import com.bprr.casemanagement.admin.application.AdminViews.TeamWorkloads;
import com.bprr.casemanagement.admin.application.AdminViews.UserWorkloads;
import com.bprr.casemanagement.cases.api.CaseReportFilter;
import com.bprr.casemanagement.cases.api.CaseReportingApi;
import com.bprr.casemanagement.cases.api.CaseReports;
import com.bprr.casemanagement.sla.api.SlaKind;
import com.bprr.casemanagement.sla.api.SlaReportFilter;
import com.bprr.casemanagement.sla.api.SlaReportingApi;
import com.bprr.casemanagement.sla.api.SlaReports;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Administration and reporting. Owns no tables: every figure comes from {@link CaseReportingApi} or
 * {@link SlaReportingApi}. Turns the modules' per-day figures into day, week or month trends.
 */
@Service
public class AdminReportService {

    private static final Duration DEFAULT_TREND_PERIOD = Duration.ofDays(30);

    private final CaseReportingApi cases;
    private final SlaReportingApi sla;
    private final Clock clock;

    public AdminReportService(CaseReportingApi cases, SlaReportingApi sla, Clock clock) {
        this.cases = cases;
        this.sla = sla;
        this.clock = clock;
    }

    public Dashboard dashboard(CaseReportFilter filter) {
        var users = cases.workloadByUser(filter);
        return new Dashboard(now(), cases.overview(filter), cases.countByStatus(filter),
                cases.countByPriority(filter.onlyOpen()), sla.summary(slaFilter(filter)),
                sla.upcoming(slaFilter(filter), Duration.ofHours(24), 10),
                users.subList(0, Math.min(10, users.size())), cases.workloadByTeam(filter));
    }

    public StatusSummary statusSummary(CaseReportFilter filter) {
        var byStatus = cases.countByStatus(filter);
        return new StatusSummary(now(), byStatus.values().stream().mapToLong(Long::longValue).sum(), byStatus);
    }

    public PrioritySummary prioritySummary(CaseReportFilter filter) {
        return new PrioritySummary(now(), cases.countByPriority(filter), cases.countByPriority(filter.onlyOpen()),
                cases.countBySeverity(filter));
    }

    public BreakdownSummary breakdown(CaseReportFilter filter) {
        return new BreakdownSummary(now(), cases.countByType(filter), cases.countByCategory(filter));
    }

    public SlaSummary slaSummary(CaseReportFilter filter) {
        var slaFilter = slaFilter(filter);
        return new SlaSummary(now(), filter.from(), filter.to(), sla.summary(slaFilter),
                sla.upcoming(slaFilter, Duration.ofHours(24), 20));
    }

    public UserWorkloads userWorkload(CaseReportFilter filter) {
        return new UserWorkloads(now(), cases.overview(filter).unassignedOpenCases(), cases.workloadByUser(filter));
    }

    public TeamWorkloads teamWorkload(CaseReportFilter filter) {
        return new TeamWorkloads(now(), cases.workloadByTeam(filter));
    }

    /** Cases opened, resolved and closed per day, week or month; the last 30 days by default. */
    public CaseTrend caseTrend(CaseReportFilter filter, TrendInterval interval) {
        var period = withPeriod(filter);
        Map<LocalDate, long[]> buckets = emptyBuckets(period, interval, 3);
        for (CaseReports.DailyCounts day : cases.dailyCounts(period)) {
            long[] b = buckets.get(interval.periodStart(day.day()));
            if (b != null) {
                b[0] += day.opened();
                b[1] += day.resolved();
                b[2] += day.closed();
            }
        }
        List<CaseTrendPoint> points = new ArrayList<>();
        buckets.forEach((start, b) -> points.add(new CaseTrendPoint(start, b[0], b[1], b[2])));
        return new CaseTrend(interval, period.from(), period.to(), points,
                points.stream().mapToLong(CaseTrendPoint::opened).sum(),
                points.stream().mapToLong(CaseTrendPoint::resolved).sum(),
                points.stream().mapToLong(CaseTrendPoint::closed).sum());
    }

    /** Missed SLA deadlines per day, week or month; the last 30 days by default. */
    public SlaBreachTrend slaBreachTrend(CaseReportFilter filter, TrendInterval interval) {
        var period = withPeriod(filter);
        Map<LocalDate, long[]> buckets = emptyBuckets(period, interval, 2);
        for (SlaReports.DailyBreaches day : sla.dailyBreaches(slaFilter(period))) {
            long[] b = buckets.get(interval.periodStart(day.day()));
            if (b != null) {
                b[day.kind() == SlaKind.RESPONSE ? 0 : 1] += day.breaches();
            }
        }
        List<SlaBreachPoint> points = new ArrayList<>();
        buckets.forEach((start, b) -> points.add(new SlaBreachPoint(start, b[0], b[1], b[0] + b[1])));
        return new SlaBreachTrend(interval, period.from(), period.to(), points,
                points.stream().mapToLong(SlaBreachPoint::total).sum());
    }

    // ---- the original /reports endpoints, now built on the reporting APIs ----------------

    public LegacyReports.Summary legacySummary() {
        var all = CaseReportFilter.none();
        var overview = cases.overview(all);
        return new LegacyReports.Summary(now(), overview.totalCases(), overview.openCases(),
                overview.unassignedOpenCases(), overview.overdueOpenCases(), overview.escalatedOpenCases(),
                cases.countByStatus(all), cases.countByPriority(all.onlyOpen()), cases.countByType(all),
                overview.resolvedCases(), overview.resolvedWithinDuePercent(), overview.averageResolutionHours());
    }

    public LegacyReports.Workload legacyWorkload() {
        var all = CaseReportFilter.none();
        return new LegacyReports.Workload(now(), cases.overview(all).unassignedOpenCases(),
                cases.workloadByUser(all).stream()
                        .map(u -> new LegacyReports.AssigneeWorkload(u.assignee(), u.openCases(), u.overdueCases(),
                                u.openTasks()))
                        .toList());
    }

    // ---- helpers ---------------------------------------------------------------------------

    private CaseReportFilter withPeriod(CaseReportFilter f) {
        Instant to = f.to() != null ? f.to() : now();
        Instant from = f.from() != null ? f.from() : to.minus(DEFAULT_TREND_PERIOD);
        return new CaseReportFilter(from, to, f.status(), f.priority(), f.severity(), f.type(), f.category(),
                f.assignee(), f.teamId(), f.openOnly());
    }

    /** Every period between from and to, so a trend has no gaps. */
    static Map<LocalDate, long[]> emptyBuckets(CaseReportFilter period, TrendInterval interval, int width) {
        Map<LocalDate, long[]> buckets = new TreeMap<>();
        LocalDate first = interval.periodStart(period.from().atZone(ZoneOffset.UTC).toLocalDate());
        LocalDate last = period.to().minusNanos(1).atZone(ZoneOffset.UTC).toLocalDate();
        for (LocalDate d = first; !d.isAfter(last); d = interval.next(d)) {
            buckets.put(d, new long[width]);
        }
        return buckets;
    }

    private static SlaReportFilter slaFilter(CaseReportFilter f) {
        return new SlaReportFilter(f.from(), f.to(), f.type() == null ? null : f.type().name(),
                f.priority() == null ? null : f.priority().name(), f.severity() == null ? null : f.severity().name(),
                f.category());
    }

    private Instant now() {
        return Instant.now(clock);
    }
}
