package com.bprr.casemanagement.sla.domain;

import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.sla.api.CaseSlaRequest;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SlaPolicyTest {

    private static final BusinessCalendar CALENDAR = new BusinessCalendar("24x7", "UTC", true);

    private static SlaPolicy policy(long id, String type, String priority, String category) {
        var p = new SlaPolicy("p" + id, 60, CALENDAR);
        ReflectionTestUtils.setField(p, "id", id);
        p.setCaseType(type);
        p.setPriority(priority);
        p.setCategoryCode(category);
        return p;
    }

    private static CaseSlaRequest request(String type, String priority, String category) {
        return new CaseSlaRequest(CaseId.of(1), "C-1", type, priority, "MEDIUM", category, Instant.now());
    }

    @Test
    void emptyCriteriaMatchAnythingAndComparisonIgnoresCase() {
        assertThat(policy(1, null, null, null).matches(request("CLAIM", "HIGH", null))).isTrue();
        assertThat(policy(2, null, "high", null).matches(request("CLAIM", "HIGH", null))).isTrue();
        assertThat(policy(3, null, "LOW", null).matches(request("CLAIM", "HIGH", null))).isFalse();
        assertThat(policy(4, null, null, "FRAUD").matches(request("CLAIM", "HIGH", null))).isFalse();
    }

    @Test
    void theMostSpecificMatchWinsAndTiesGoToTheOldest() {
        var generic = policy(1, null, "HIGH", null);
        var specific = policy(2, "CLAIM", "HIGH", null);
        var alsoSpecific = policy(3, null, "HIGH", "FRAUD");
        var req = request("CLAIM", "HIGH", "FRAUD");

        var chosen = List.of(generic, alsoSpecific, specific).stream()
                .filter(p -> p.matches(req)).min(SlaPolicy.mostSpecificFirst()).orElseThrow();

        assertThat(chosen).isSameAs(specific);
    }

    @Test
    void inactivePoliciesNeverMatch() {
        var p = policy(1, null, null, null);
        p.setActive(false);
        assertThat(p.matches(request("CLAIM", "HIGH", null))).isFalse();
    }

    @Test
    void pauseStatusesAreNormalized() {
        var p = policy(1, null, null, null);
        p.setPauseStatusSet(Set.of(" pending "));
        assertThat(p.pauses("PENDING")).isTrue();
        assertThat(p.pauses("pending")).isTrue();
        assertThat(p.pauses("IN_PROGRESS")).isFalse();
    }
}
