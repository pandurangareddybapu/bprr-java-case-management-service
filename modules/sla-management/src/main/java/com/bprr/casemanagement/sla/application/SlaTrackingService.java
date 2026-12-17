package com.bprr.casemanagement.sla.application;

import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.sla.api.CaseSlaRequest;
import com.bprr.casemanagement.sla.api.CaseSlaStatus;
import com.bprr.casemanagement.sla.api.SlaApi;
import com.bprr.casemanagement.sla.api.SlaKind;
import com.bprr.casemanagement.sla.api.SlaMilestone;
import com.bprr.casemanagement.sla.domain.SlaBreachRecord;
import com.bprr.casemanagement.sla.domain.SlaEscalationLevel;
import com.bprr.casemanagement.sla.domain.SlaPolicy;
import com.bprr.casemanagement.sla.domain.SlaTracking;
import com.bprr.casemanagement.sla.domain.WorkingCalendar;
import com.bprr.casemanagement.sla.infrastructure.SlaBreachRecordRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaPolicyRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaTrackingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Implementation of {@link SlaApi}. Joins the caller's transaction, so the case change and the SLA
 * change commit (or roll back) together.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class SlaTrackingService implements SlaApi {

    private final SlaTrackingRepository trackings;
    private final SlaPolicyRepository policies;
    private final SlaBreachRecordRepository breaches;
    private final Clock clock;

    SlaTrackingService(SlaTrackingRepository trackings, SlaPolicyRepository policies,
                       SlaBreachRecordRepository breaches, Clock clock) {
        this.trackings = trackings;
        this.policies = policies;
        this.breaches = breaches;
        this.clock = clock;
    }

    @Override
    public Optional<CaseSlaStatus> startTracking(CaseSlaRequest request) {
        if (!trackings.findByCaseId(request.caseId().value()).isEmpty()) {
            return reclassify(request);
        }
        var policy = choosePolicy(request);
        if (policy.isEmpty()) {
            return Optional.empty();
        }
        var p = policy.get();
        WorkingCalendar calendar = p.getCalendar().toWorkingCalendar();
        Instant start = request.startedAt() != null ? request.startedAt() : Instant.now(clock);
        var resolution = new SlaTracking(request.caseId().value(), request.caseNumber(), SlaKind.RESOLUTION, p.getId(),
                p.getResolutionMinutes(), start, calendar);
        describe(resolution, request);
        trackings.save(resolution);
        if (p.getResponseMinutes() != null) {
            var response = new SlaTracking(request.caseId().value(), request.caseNumber(), SlaKind.RESPONSE,
                    p.getId(), p.getResponseMinutes(), start, calendar);
            describe(response, request);
            trackings.save(response);
        }
        return status(request.caseId());
    }

    @Override
    public Optional<CaseSlaStatus> reclassify(CaseSlaRequest request) {
        var clocks = trackings.findByCaseId(request.caseId().value());
        if (clocks.isEmpty()) {
            return startTracking(request);
        }
        clocks.forEach(t -> describe(t, request));
        var policy = choosePolicy(request);
        if (policy.isEmpty()) {
            return status(request.caseId()); // keep the current targets rather than dropping the SLA
        }
        var p = policy.get();
        WorkingCalendar calendar = p.getCalendar().toWorkingCalendar();
        Instant now = Instant.now(clock);
        for (SlaTracking t : clocks) {
            Integer target = p.targetMinutes(t.getKind());
            if (target == null || !t.isOpen()) {
                continue;
            }
            t.retarget(now, target, p.getId(), calendar);
            long percent = t.percentUsed(now, calendar);
            int reached = p.levelsFor(t.getKind()).stream().filter(l -> l.getThresholdPercent() <= percent)
                    .mapToInt(SlaEscalationLevel::getLevel).max().orElse(0);
            t.lowerLevelTo(reached);
        }
        return status(request.caseId());
    }

    @Override
    public Optional<CaseSlaStatus> statusChanged(CaseId caseId, String status, SlaMilestone milestone) {
        var clocks = trackings.findByCaseId(caseId.value());
        if (clocks.isEmpty()) {
            return Optional.empty();
        }
        Instant now = Instant.now(clock);
        Map<Long, SlaPolicy> policyById = policiesOf(clocks);
        for (SlaTracking t : clocks) {
            SlaPolicy policy = policyById.get(t.getPolicyId());
            WorkingCalendar calendar = policy.getCalendar().toWorkingCalendar();
            boolean completes = milestone == SlaMilestone.COMPLETED
                    || (milestone == SlaMilestone.RESPONDED && t.getKind() == SlaKind.RESPONSE);
            if (completes) {
                if (t.complete(now, calendar)) {
                    breaches.save(new SlaBreachRecord(t, now));
                }
            } else if (milestone == SlaMilestone.REOPENED && t.getKind() == SlaKind.RESOLUTION && !t.isOpen()) {
                t.restart(now, policy.getResolutionMinutes(), policy.getId(), calendar);
            }
            if (t.isOpen()) {
                if (policy.pauses(status)) {
                    t.pause(now, calendar);
                } else {
                    t.resume(now, calendar);
                }
            }
        }
        return status(caseId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CaseSlaStatus> status(CaseId caseId) {
        var clocks = trackings.findByCaseId(caseId.value());
        return clocks.isEmpty() ? Optional.empty() : Optional.of(toStatus(caseId, clocks, policiesOf(clocks)));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<CaseId, CaseSlaStatus> statuses(Collection<CaseId> caseIds) {
        if (caseIds.isEmpty()) {
            return Map.of();
        }
        var all = trackings.findByCaseIdIn(caseIds.stream().map(CaseId::value).toList());
        Map<Long, SlaPolicy> policyById = policiesOf(all);
        Map<CaseId, CaseSlaStatus> result = new HashMap<>();
        all.stream().collect(Collectors.groupingBy(SlaTracking::getCaseId, LinkedHashMap::new, Collectors.toList()))
                .forEach((caseId, clocks) -> result.put(CaseId.of(caseId),
                        toStatus(CaseId.of(caseId), clocks, policyById)));
        return result;
    }

    private static void describe(SlaTracking t, CaseSlaRequest r) {
        t.describeCase(upper(r.caseType()), upper(r.priority()), upper(r.severity()), upper(r.category()));
    }

    private static String upper(String value) {
        return value == null ? null : value.toUpperCase(java.util.Locale.ROOT);
    }

    private Optional<SlaPolicy> choosePolicy(CaseSlaRequest request) {
        return policies.findByActiveTrue().stream()
                .filter(p -> p.matches(request))
                .min(SlaPolicy.mostSpecificFirst());
    }

    private Map<Long, SlaPolicy> policiesOf(List<SlaTracking> clocks) {
        return policies.findAllById(clocks.stream().map(SlaTracking::getPolicyId).distinct().toList())
                .stream().collect(Collectors.toMap(SlaPolicy::getId, p -> p));
    }

    private CaseSlaStatus toStatus(CaseId caseId, List<SlaTracking> clocks, Map<Long, SlaPolicy> policyById) {
        Instant now = Instant.now(clock);
        SlaTracking resolution = clocks.stream().filter(t -> t.getKind() == SlaKind.RESOLUTION).findFirst().orElseThrow();
        SlaPolicy policy = policyById.get(resolution.getPolicyId());
        WorkingCalendar calendar = policy.getCalendar().toWorkingCalendar();
        var response = clocks.stream().filter(t -> t.getKind() == SlaKind.RESPONSE).findFirst()
                .map(t -> t.toClock(now, policyById.get(t.getPolicyId()).getCalendar().toWorkingCalendar()))
                .orElse(null);
        return new CaseSlaStatus(caseId, policy.getId(), policy.getName(), policy.getCalendar().getName(),
                response, resolution.toClock(now, calendar));
    }
}
