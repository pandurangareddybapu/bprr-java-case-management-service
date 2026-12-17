package com.bprr.casemanagement.sla.domain;

import com.bprr.casemanagement.sla.api.SlaClockState;
import com.bprr.casemanagement.sla.api.SlaKind;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class SlaTrackingTest {

    private static final WorkingCalendar CAL = WorkingCalendar.TWENTY_FOUR_SEVEN;
    private static final Instant T0 = Instant.parse("2026-12-01T00:00:00Z");

    private static SlaTracking tenHourClock() {
        return new SlaTracking(1L, "CASE-1", SlaKind.RESOLUTION, 1L, 600, T0, CAL);
    }

    @Test
    void deadlineIsStartPlusTarget() {
        var t = tenHourClock();
        assertThat(t.getDeadline()).isEqualTo(T0.plus(Duration.ofHours(10)));
        assertThat(t.state(T0.plusSeconds(1))).isEqualTo(SlaClockState.RUNNING);
        assertThat(t.percentUsed(T0.plus(Duration.ofHours(8)), CAL)).isEqualTo(80);
        assertThat(t.percentUsed(T0.plus(Duration.ofHours(15)), CAL)).isEqualTo(150);
    }

    @Test
    void timeSpentPausedDoesNotCount() {
        var t = tenHourClock();
        t.pause(T0.plus(Duration.ofHours(4)), CAL);
        assertThat(t.state(T0.plus(Duration.ofHours(20)))).isEqualTo(SlaClockState.PAUSED);

        t.resume(T0.plus(Duration.ofHours(7)), CAL);

        assertThat(t.getDeadline()).isEqualTo(T0.plus(Duration.ofHours(13)));
        assertThat(t.toClock(T0.plus(Duration.ofHours(7)), CAL).pausedSeconds()).isEqualTo(3 * 3600);
    }

    @Test
    void pausingAfterTheDeadlineDoesNotHideTheBreach() {
        var t = tenHourClock();
        t.pause(T0.plus(Duration.ofHours(11)), CAL);
        assertThat(t.state(T0.plus(Duration.ofHours(12)))).isEqualTo(SlaClockState.BREACHED);
        t.resume(T0.plus(Duration.ofHours(20)), CAL);
        assertThat(t.getDeadline()).isEqualTo(T0.plus(Duration.ofHours(10)));
    }

    @Test
    void completingLateIsDetectedAsABreach() {
        var onTime = tenHourClock();
        assertThat(onTime.complete(T0.plus(Duration.ofHours(9)), CAL)).isFalse();
        assertThat(onTime.state(T0.plus(Duration.ofHours(20)))).isEqualTo(SlaClockState.MET);

        var late = tenHourClock();
        assertThat(late.complete(T0.plus(Duration.ofHours(11)), CAL)).isTrue();
        assertThat(late.getBreachedAt()).isEqualTo(late.getDeadline());
        assertThat(late.state(T0.plus(Duration.ofHours(20)))).isEqualTo(SlaClockState.MISSED);
        assertThat(late.complete(T0.plus(Duration.ofHours(12)), CAL)).isFalse(); // idempotent
    }

    @Test
    void restartBeginsANewCycle() {
        var t = tenHourClock();
        t.raiseLevel(2);
        t.complete(T0.plus(Duration.ofHours(11)), CAL);

        Instant reopened = T0.plus(Duration.ofDays(2));
        t.restart(reopened, 600, 1L, CAL);

        assertThat(t.isOpen()).isTrue();
        assertThat(t.getBreachedAt()).isNull();
        assertThat(t.getEscalationLevel()).isZero();
        assertThat(t.getDeadline()).isEqualTo(reopened.plus(Duration.ofHours(10)));
    }

    @Test
    void retargetCountsFromTheOriginalStartAndClearsABreachThatNoLongerApplies() {
        var t = tenHourClock();
        t.markBreached();
        Instant now = T0.plus(Duration.ofHours(12));

        t.retarget(now, 24 * 60, 2L, CAL);

        assertThat(t.getDeadline()).isEqualTo(T0.plus(Duration.ofHours(24)));
        assertThat(t.getBreachedAt()).isNull();
        assertThat(t.getPolicyId()).isEqualTo(2L);
    }

    @Test
    void retargetKeepsPausedTimeOutOfTheCount() {
        var t = tenHourClock();
        t.pause(T0.plus(Duration.ofHours(1)), CAL);
        t.resume(T0.plus(Duration.ofHours(3)), CAL); // 2 hours paused

        t.retarget(T0.plus(Duration.ofHours(4)), 5 * 60, 1L, CAL);

        assertThat(t.getDeadline()).isEqualTo(T0.plus(Duration.ofHours(7)));
    }
}
