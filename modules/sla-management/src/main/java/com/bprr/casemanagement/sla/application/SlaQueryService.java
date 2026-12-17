package com.bprr.casemanagement.sla.application;

import com.bprr.casemanagement.shared.PageResponse;
import com.bprr.casemanagement.sla.api.SlaKind;
import com.bprr.casemanagement.sla.application.SlaViews.BreachView;
import com.bprr.casemanagement.sla.application.SlaViews.Dashboard;
import com.bprr.casemanagement.sla.application.SlaViews.EscalationView;
import com.bprr.casemanagement.sla.application.SlaViews.KindSummary;
import com.bprr.casemanagement.sla.application.SlaViews.MonitoringRunView;
import com.bprr.casemanagement.sla.application.SlaViews.UpcomingDeadlineView;
import com.bprr.casemanagement.sla.domain.SlaMonitoringRun;
import com.bprr.casemanagement.sla.infrastructure.SlaBreachRecordRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaEscalationRecordRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaMonitoringRunRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaTrackingRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;

/** Read side of the SLA module: breaches, escalations, monitor runs and the dashboard. */
@Service
@Transactional(readOnly = true)
public class SlaQueryService {

    private static final Instant BEGINNING = Instant.parse("1970-01-01T00:00:00Z");
    private static final Instant END = Instant.parse("9999-12-31T00:00:00Z");

    private final SlaTrackingRepository trackings;
    private final SlaBreachRecordRepository breaches;
    private final SlaEscalationRecordRepository escalations;
    private final SlaMonitoringRunRepository runs;
    private final Clock clock;

    public SlaQueryService(SlaTrackingRepository trackings, SlaBreachRecordRepository breaches,
                           SlaEscalationRecordRepository escalations, SlaMonitoringRunRepository runs, Clock clock) {
        this.trackings = trackings;
        this.breaches = breaches;
        this.escalations = escalations;
        this.runs = runs;
        this.clock = clock;
    }

    public PageResponse<BreachView> breaches(Long caseId, Instant from, Instant to, Pageable pageable) {
        return PageResponse.of(breaches.search(caseId, orBeginning(from), orEnd(to), pageable),
                b -> new BreachView(b.getId(), b.getCaseId(), b.getCaseNumber(), b.getKind(), b.getDeadline(),
                        b.getDetectedAt()));
    }

    public PageResponse<EscalationView> escalations(Long caseId, Instant from, Instant to, Pageable pageable) {
        return PageResponse.of(escalations.search(caseId, orBeginning(from), orEnd(to), pageable),
                e -> new EscalationView(e.getId(), e.getCaseId(), e.getCaseNumber(), e.getKind(), e.getLevel(),
                        e.getThresholdPercent(), e.getEscalatedAt(), e.getEventId()));
    }

    public PageResponse<MonitoringRunView> monitoringRuns(Pageable pageable) {
        return PageResponse.of(runs.findAllByOrderByStartedAtDesc(pageable), SlaQueryService::toView);
    }

    /** @param days the period for compliance and breach counts, ending now */
    public Dashboard dashboard(int days) {
        Instant now = Instant.now(clock);
        Instant since = now.minus(Duration.ofDays(days));
        var kinds = Arrays.stream(SlaKind.values()).map(kind -> {
            long met = trackings.countByKindAndMetAtIsNotNullAndMetAtGreaterThanEqual(kind, since);
            long onTime = trackings.countByKindAndMetAtIsNotNullAndMetAtGreaterThanEqualAndBreachedAtIsNull(kind, since);
            return new KindSummary(kind,
                    trackings.countByKindAndMetAtIsNullAndPausedSinceIsNull(kind),
                    trackings.countByKindAndMetAtIsNullAndPausedSinceIsNotNull(kind),
                    trackings.countApproaching(kind),
                    trackings.countByKindAndMetAtIsNullAndBreachedAtIsNotNull(kind),
                    met, onTime, met == 0 ? null : Math.round(onTime * 1000.0 / met) / 10.0);
        }).toList();
        var upcoming = trackings.findDueBefore(now.plus(Duration.ofHours(24)), PageRequest.of(0, 20)).stream()
                .filter(t -> t.getDeadline().isAfter(now))
                .map(t -> new UpcomingDeadlineView(t.getCaseId(), t.getCaseNumber(), t.getKind(), t.getDeadline(),
                        t.getEscalationLevel()))
                .toList();
        var lastRun = runs.findAllByOrderByStartedAtDesc(PageRequest.of(0, 1)).stream().findFirst()
                .map(SlaQueryService::toView).orElse(null);
        return new Dashboard(since, kinds, breaches.countByDetectedAtGreaterThanEqual(since), upcoming, lastRun);
    }

    private static MonitoringRunView toView(SlaMonitoringRun r) {
        return new MonitoringRunView(r.getId(), r.getStartedAt(), r.getFinishedAt(), r.getStatus(), r.getChecked(),
                r.getLevelsRaised(), r.getBreaches(), r.getFailures(), r.getError());
    }

    private static Instant orBeginning(Instant from) {
        return from != null ? from : BEGINNING;
    }

    private static Instant orEnd(Instant to) {
        return to != null ? to : END;
    }
}
