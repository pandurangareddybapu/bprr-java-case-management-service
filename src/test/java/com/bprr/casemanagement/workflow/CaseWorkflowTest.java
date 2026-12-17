package com.bprr.casemanagement.workflow;

import com.bprr.casemanagement.domain.CaseStatus;
import com.bprr.casemanagement.exception.InvalidStatusTransitionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaseWorkflowTest {

    @ParameterizedTest
    @CsvSource({
            "NEW, ASSIGNED", "ASSIGNED, IN_PROGRESS", "IN_PROGRESS, PENDING_INFO", "PENDING_INFO, IN_PROGRESS",
            "IN_PROGRESS, RESOLVED", "RESOLVED, CLOSED", "RESOLVED, REOPENED", "CLOSED, REOPENED",
            "REOPENED, IN_PROGRESS"
    })
    void allowsValidTransitions(CaseStatus from, CaseStatus to) {
        assertThat(CaseWorkflow.canTransition(from, to)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"NEW, IN_PROGRESS", "CLOSED, IN_PROGRESS", "RESOLVED, ASSIGNED", "PENDING_INFO, CLOSED"})
    void rejectsInvalidTransitions(CaseStatus from, CaseStatus to) {
        assertThat(CaseWorkflow.canTransition(from, to)).isFalse();
        assertThatThrownBy(() -> CaseWorkflow.requireTransition(from, to))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @ParameterizedTest
    @EnumSource(CaseStatus.class)
    void everyStatusHasAWayOut(CaseStatus status) {
        assertThat(CaseWorkflow.allowedTransitions(status)).isNotEmpty().doesNotContain(status);
    }

    @Test
    void closedCaseCanOnlyBeReopened() {
        assertThat(CaseWorkflow.allowedTransitions(CaseStatus.CLOSED)).containsExactly(CaseStatus.REOPENED);
    }
}
