package com.bprr.casemanagement.sla.application;

import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.sla.api.events.SlaApproachingEvent;
import com.bprr.casemanagement.sla.api.events.SlaBreachedEvent;
import com.bprr.casemanagement.sla.domain.SlaBreachRecord;
import com.bprr.casemanagement.sla.domain.SlaEscalationLevel;
import com.bprr.casemanagement.sla.domain.SlaEscalationRecord;
import com.bprr.casemanagement.sla.domain.SlaMonitoringRun;
import com.bprr.casemanagement.sla.domain.SlaTracking;
import com.bprr.casemanagement.sla.domain.WorkingCalendar;
import com.bprr.casemanagement.sla.infrastructure.SlaBreachRecordRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaEscalationRecordRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaMonitoringRunRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaPolicyRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaTrackingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Finds running clocks that crossed escalation levels and raises them.
 * <p>
 * Each clock is handled in its own transaction: the level is raised, the history row written and the
 * event published together, and listeners run only after that commit. A level is therefore raised
 * exactly once, even if the run is interrupted. {@code @Version} on the clock stops two instances from
 * raising the same level, and ShedLock normally keeps a second instance from running at all.
 */
@Service
public class SlaMonitorService {

    private static final Logger log = LoggerFactory.getLogger(SlaMonitorService.class);

    /** Totals of one monitor run. */
    public record RunResult(int checked, int levelsRaised, int breaches, int failures) {
    }

    private record ClockResult(int levelsRaised, int breaches) {
    }

    private final SlaTrackingRepository trackings;
    private final SlaPolicyRepository policies;
    private final SlaBreachRecordRepository breaches;
    private final SlaEscalationRecordRepository escalations;
    private final SlaMonitoringRunRepository runs;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final Clock clock;

    SlaMonitorService(SlaTrackingRepository trackings, SlaPolicyRepository policies, SlaBreachRecordRepository breaches,
                      SlaEscalationRecordRepository escalations, SlaMonitoringRunRepository runs,
                      ApplicationEventPublisher events, PlatformTransactionManager transactionManager, Clock clock) {
        this.trackings = trackings;
        this.policies = policies;
        this.breaches = breaches;
        this.escalations = escalations;
        this.runs = runs;
        this.events = events;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    /** Checks every running clock once. Safe to call at any time. */
    public RunResult runOnce() {
        var run = transaction.execute(s -> runs.save(new SlaMonitoringRun(Instant.now(clock))));
        List<Long> ids = trackings.findRunningIds();
        int raised = 0;
        int breached = 0;
        int failures = 0;
        String firstError = null;
        for (Long id : ids) {
            try {
                ClockResult result = transaction.execute(s -> check(id));
                raised += result.levelsRaised();
                breached += result.breaches();
            } catch (RuntimeException ex) {
                failures++;
                firstError = firstError != null ? firstError : "clock %d: %s".formatted(id, ex.getMessage());
                log.warn("SLA monitor could not process clock {}", id, ex);
            }
        }
        int checked = ids.size();
        int levels = raised;
        int breachCount = breached;
        int failed = failures;
        String error = firstError;
        transaction.executeWithoutResult(s -> {
            var saved = runs.findById(run.getId()).orElseThrow();
            saved.finish(Instant.now(clock), checked, levels, breachCount, failed, error);
        });
        if (raised > 0 || failures > 0) {
            log.info("SLA monitor: {} clock(s) checked, {} level(s) raised, {} breach(es), {} failure(s)",
                    checked, raised, breached, failures);
        }
        return new RunResult(checked, raised, breached, failures);
    }

    private ClockResult check(Long trackingId) {
        var tracking = trackings.findById(trackingId).orElse(null);
        if (tracking == null || !tracking.isOpen() || tracking.isPaused()) {
            return new ClockResult(0, 0);
        }
        var policy = policies.findById(tracking.getPolicyId()).orElseThrow();
        WorkingCalendar calendar = policy.getCalendar().toWorkingCalendar();
        Instant now = Instant.now(clock);
        long percent = tracking.percentUsed(now, calendar);
        int raised = 0;
        int breachCount = 0;
        for (SlaEscalationLevel level : policy.levelsFor(tracking.getKind())) {
            if (level.getLevel() <= tracking.getEscalationLevel() || level.getThresholdPercent() > percent) {
                continue;
            }
            if (level.isBreach() && tracking.getBreachedAt() == null) {
                tracking.markBreached();
                breaches.save(new SlaBreachRecord(tracking, now));
                breachCount++;
            }
            UUID eventId = UUID.randomUUID();
            tracking.raiseLevel(level.getLevel());
            escalations.save(new SlaEscalationRecord(tracking, level, eventId, now));
            publish(tracking, level, eventId, now);
            raised++;
        }
        // A clock past its deadline is breached even when its policy has no 100% level.
        if (percent >= 100 && tracking.getBreachedAt() == null) {
            tracking.markBreached();
            breaches.save(new SlaBreachRecord(tracking, now));
            breachCount++;
        }
        return new ClockResult(raised, breachCount);
    }

    private void publish(SlaTracking t, SlaEscalationLevel level, UUID eventId, Instant now) {
        CaseId caseId = CaseId.of(t.getCaseId());
        if (level.isBreach()) {
            events.publishEvent(new SlaBreachedEvent(eventId, now, caseId, t.getCaseNumber(), t.getKind(),
                    level.getLevel(), level.getThresholdPercent(), t.getDeadline(), level.notifyUserList(),
                    level.isEscalateCase()));
        } else {
            events.publishEvent(new SlaApproachingEvent(eventId, now, caseId, t.getCaseNumber(), t.getKind(),
                    level.getLevel(), level.getThresholdPercent(), t.getDeadline(), level.notifyUserList()));
        }
    }
}
