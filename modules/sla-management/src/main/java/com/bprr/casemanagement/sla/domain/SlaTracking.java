package com.bprr.casemanagement.sla.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import com.bprr.casemanagement.sla.api.SlaClock;
import com.bprr.casemanagement.sla.api.SlaClockState;
import com.bprr.casemanagement.sla.api.SlaKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;

/**
 * One SLA clock of one case (one row per case and kind).
 * <p>
 * Pausing remembers the working time left; resuming sets a new deadline that much working time
 * after the resume, so time spent paused never counts. A clock paused after its deadline stays breached.
 */
@Entity
@Table(name = "sla_tracking")
public class SlaTracking extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false, updatable = false)
    private Long caseId;

    @Column(name = "case_number", nullable = false, length = 30)
    private String caseNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "sla_kind", nullable = false, length = 20, updatable = false)
    private SlaKind kind;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    /** Copies of the case's attributes when the policy was chosen, so SLA reports can be filtered by them. */
    @Column(name = "case_type", length = 30)
    private String caseType;

    @Column(length = 20)
    private String priority;

    @Column(length = 20)
    private String severity;

    @Column(name = "category_code", length = 50)
    private String categoryCode;

    @Column(name = "target_minutes", nullable = false)
    private long targetMinutes;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(nullable = false)
    private Instant deadline;

    @Column(name = "paused_since")
    private Instant pausedSince;

    @Column(name = "remaining_at_pause_seconds")
    private Long remainingAtPauseSeconds;

    @Column(name = "paused_seconds", nullable = false)
    private long pausedSeconds;

    @Column(name = "met_at")
    private Instant metAt;

    @Column(name = "breached_at")
    private Instant breachedAt;

    @Column(name = "escalation_level", nullable = false)
    private int escalationLevel;

    @Version
    private long version;

    protected SlaTracking() {
    }

    public SlaTracking(long caseId, String caseNumber, SlaKind kind, long policyId, long targetMinutes,
                       Instant startedAt, WorkingCalendar calendar) {
        this.caseId = caseId;
        this.caseNumber = caseNumber;
        this.kind = kind;
        this.policyId = policyId;
        this.targetMinutes = targetMinutes;
        this.startedAt = startedAt;
        this.deadline = calendar.add(startedAt, target());
    }

    /** Remembers the case attributes the policy was chosen for (see {@code reclassify}). */
    public void describeCase(String caseType, String priority, String severity, String categoryCode) {
        this.caseType = caseType;
        this.priority = priority;
        this.severity = severity;
        this.categoryCode = categoryCode;
    }

    public boolean isOpen() {
        return metAt == null;
    }

    public boolean isPaused() {
        return pausedSince != null;
    }

    public void pause(Instant now, WorkingCalendar calendar) {
        if (!isOpen() || isPaused()) {
            return;
        }
        // Rounded up, so pausing never brings the deadline forward
        Duration remaining = calendar.between(now, deadline);
        remainingAtPauseSeconds = remaining.toSeconds() + (remaining.toNanosPart() > 0 ? 1 : 0);
        pausedSince = now;
    }

    public void resume(Instant now, WorkingCalendar calendar) {
        if (!isPaused()) {
            return;
        }
        pausedSeconds += calendar.between(pausedSince, now).toSeconds();
        if (remainingAtPauseSeconds != null && remainingAtPauseSeconds > 0) {
            deadline = calendar.add(now, Duration.ofSeconds(remainingAtPauseSeconds));
        }
        pausedSince = null;
        remainingAtPauseSeconds = null;
    }

    /**
     * Stops the clock.
     *
     * @return true when the clock was found breached only now (met after the deadline, unseen by the monitor)
     */
    public boolean complete(Instant now, WorkingCalendar calendar) {
        if (!isOpen()) {
            return false;
        }
        resume(now, calendar);
        metAt = now;
        if (now.isAfter(deadline) && breachedAt == null) {
            breachedAt = deadline;
            return true;
        }
        return false;
    }

    /** Starts the clock again from {@code now}, e.g. when a resolved case is reopened. */
    public void restart(Instant now, long newTargetMinutes, long newPolicyId, WorkingCalendar calendar) {
        policyId = newPolicyId;
        targetMinutes = newTargetMinutes;
        startedAt = now;
        deadline = calendar.add(now, target());
        pausedSince = null;
        remainingAtPauseSeconds = null;
        pausedSeconds = 0;
        metAt = null;
        breachedAt = null;
        escalationLevel = 0;
    }

    /**
     * Applies a new target (after the case was reclassified), counted from the original start plus the
     * time already spent paused. A clock whose new deadline is in the future is no longer breached.
     */
    public void retarget(Instant now, long newTargetMinutes, long newPolicyId, WorkingCalendar calendar) {
        if (!isOpen()) {
            return;
        }
        boolean wasPaused = isPaused();
        resume(now, calendar);
        policyId = newPolicyId;
        targetMinutes = newTargetMinutes;
        deadline = calendar.add(startedAt, target().plusSeconds(pausedSeconds));
        if (deadline.isAfter(now)) {
            breachedAt = null;
        }
        if (wasPaused) {
            pause(now, calendar);
        }
    }

    /** Working time used, in percent of the target (can exceed 100). */
    public long percentUsed(Instant now, WorkingCalendar calendar) {
        long target = target().toSeconds();
        if (target == 0) {
            return 100;
        }
        long elapsed = now.isBefore(deadline)
                ? target - calendar.between(now, deadline).toSeconds()
                : target + calendar.between(deadline, now).toSeconds();
        return Math.max(0, elapsed * 100 / target);
    }

    public void markBreached() {
        if (breachedAt == null) {
            breachedAt = deadline;
        }
    }

    public void raiseLevel(int level) {
        if (level > escalationLevel) {
            escalationLevel = level;
        }
    }

    /** After a retarget the clock may have dropped below levels it had reached; they can fire again. */
    public void lowerLevelTo(int level) {
        if (level < escalationLevel) {
            escalationLevel = level;
        }
    }

    public SlaClockState state(Instant now) {
        if (metAt != null) {
            return breachedAt != null ? SlaClockState.MISSED : SlaClockState.MET;
        }
        if (breachedAt != null) {
            return SlaClockState.BREACHED;
        }
        if (isPaused()) {
            return remainingAtPauseSeconds != null && remainingAtPauseSeconds == 0
                    ? SlaClockState.BREACHED : SlaClockState.PAUSED;
        }
        return now.isAfter(deadline) ? SlaClockState.BREACHED : SlaClockState.RUNNING;
    }

    public SlaClock toClock(Instant now, WorkingCalendar calendar) {
        Long remaining = metAt != null ? null
                : isPaused() ? remainingAtPauseSeconds
                : Long.valueOf(calendar.between(now, deadline).toSeconds());
        return new SlaClock(kind, state(now), targetMinutes, startedAt, deadline, remaining, pausedSince,
                pausedSeconds, metAt, breachedAt, escalationLevel);
    }

    private Duration target() {
        return Duration.ofMinutes(targetMinutes);
    }

    public Long getId() {
        return id;
    }

    public Long getCaseId() {
        return caseId;
    }

    public String getCaseNumber() {
        return caseNumber;
    }

    public SlaKind getKind() {
        return kind;
    }

    public Long getPolicyId() {
        return policyId;
    }

    public Instant getDeadline() {
        return deadline;
    }

    public Instant getMetAt() {
        return metAt;
    }

    public Instant getBreachedAt() {
        return breachedAt;
    }

    public int getEscalationLevel() {
        return escalationLevel;
    }
}
