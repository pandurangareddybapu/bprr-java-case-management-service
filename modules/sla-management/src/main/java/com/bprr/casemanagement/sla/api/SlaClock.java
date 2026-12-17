package com.bprr.casemanagement.sla.api;

import java.time.Instant;

/**
 * One SLA clock of a case. Times are counted in the policy's business calendar.
 *
 * @param remainingSeconds working time left before the deadline (0 once past it); null when met
 * @param pausedSeconds    working time spent paused so far
 */
public record SlaClock(
        SlaKind kind,
        SlaClockState state,
        long targetMinutes,
        Instant startedAt,
        Instant deadline,
        Long remainingSeconds,
        Instant pausedSince,
        long pausedSeconds,
        Instant metAt,
        Instant breachedAt,
        int escalationLevel) {
}
