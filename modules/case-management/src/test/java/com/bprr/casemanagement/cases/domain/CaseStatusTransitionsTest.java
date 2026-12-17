package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.cases.api.CaseStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaseStatusTransitionsTest {

    @ParameterizedTest
    @CsvSource({
            "NEW, ASSIGNED", "NEW, ESCALATED", "NEW, CLOSED", "ASSIGNED, IN_PROGRESS", "IN_PROGRESS, PENDING",
            "PENDING, IN_PROGRESS", "IN_PROGRESS, ESCALATED", "ESCALATED, ASSIGNED", "ESCALATED, IN_PROGRESS",
            "IN_PROGRESS, RESOLVED", "RESOLVED, CLOSED", "RESOLVED, REOPENED", "CLOSED, REOPENED",
            "REOPENED, IN_PROGRESS"
    })
    void allowsValidTransitions(CaseStatus from, CaseStatus to) {
        assertThat(CaseStatusTransitions.isAllowed(from, to)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"NEW, IN_PROGRESS", "CLOSED, IN_PROGRESS", "RESOLVED, ASSIGNED", "PENDING, CLOSED",
            "ESCALATED, ESCALATED", "CLOSED, ESCALATED", "RESOLVED, ESCALATED"})
    void rejectsInvalidTransitions(CaseStatus from, CaseStatus to) {
        assertThat(CaseStatusTransitions.isAllowed(from, to)).isFalse();
        assertThatThrownBy(() -> CaseStatusTransitions.require(from, to))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .satisfies(ex -> assertThat(((InvalidStatusTransitionException) ex).getDetails())
                        .containsKeys("currentStatus", "requestedStatus", "allowedStatuses"));
    }

    @ParameterizedTest
    @EnumSource(CaseStatus.class)
    void everyStatusHasAWayOut(CaseStatus status) {
        assertThat(CaseStatusTransitions.allowedFrom(status)).isNotEmpty().doesNotContain(status);
    }

    @Test
    void closedCaseCanOnlyBeReopened() {
        assertThat(CaseStatusTransitions.allowedFrom(CaseStatus.CLOSED)).containsExactly(CaseStatus.REOPENED);
    }

    @ParameterizedTest
    @EnumSource(value = CaseStatus.class, names = {"NEW", "ASSIGNED", "IN_PROGRESS", "PENDING", "REOPENED"})
    void everyOpenStatusExceptEscalatedCanBeEscalated(CaseStatus status) {
        assertThat(CaseStatusTransitions.isAllowed(status, CaseStatus.ESCALATED)).isTrue();
    }
}
