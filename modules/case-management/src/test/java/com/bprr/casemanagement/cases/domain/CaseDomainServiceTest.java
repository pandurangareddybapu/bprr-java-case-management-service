package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.shared.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaseDomainServiceTest {

    private final CaseDomainService domain = new CaseDomainService(3);

    @Test
    void refusesSelfParent() {
        assertThatThrownBy(() -> domain.validateNewParent(1, 1, List.of(), 1))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("own parent");
    }

    @Test
    void refusesCycles() {
        // 3 is a child of 2, which is a child of 1. Making 1 a child of 3 closes the loop.
        assertThatThrownBy(() -> domain.validateNewParent(3, 1, List.of(2L, 1L), 3))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("cycle");
    }

    @Test
    void limitsDepth() {
        // max 3 levels: a root plus a child is fine, a grandchild is the last allowed level
        assertThatCode(() -> domain.validateNewParent(10, 20, List.of(), 2)).doesNotThrowAnyException();
        assertThatCode(() -> domain.validateNewParent(10, 20, List.of(5L), 1)).doesNotThrowAnyException();
        assertThatThrownBy(() -> domain.validateNewParent(10, 20, List.of(5L), 2))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("3 levels");
    }

    @Test
    void picksTheLeastLoadedAvailableMemberWithTheSkill() {
        var team = new Team("Claims", null);
        team.putMember("alice", Set.of("FRAUD"), true);
        team.putMember("bob", Set.of("FRAUD", "BILLING"), true);
        team.putMember("carol", Set.of("FRAUD"), false); // unavailable
        team.putMember("dave", Set.of("BILLING"), true);  // wrong skill

        var picked = domain.pickAssignee(team.getMembers(), "FRAUD", Map.of("alice", 4L, "bob", 2L, "carol", 0L));

        assertThat(picked).map(TeamMember::getUsername).contains("bob");
    }

    @Test
    void breaksTiesByUsernameAndAcceptsAnyoneWithoutARequiredSkill() {
        var team = new Team("Support", null);
        team.putMember("zoe", Set.of(), true);
        team.putMember("adam", Set.of(), true);

        assertThat(domain.pickAssignee(team.getMembers(), null, Map.of())).map(TeamMember::getUsername).contains("adam");
    }

    @Test
    void returnsNothingWhenNobodyQualifies() {
        var team = new Team("Empty", null);
        team.putMember("alice", Set.of("BILLING"), true);

        assertThat(domain.pickAssignee(team.getMembers(), "FRAUD", Map.of())).isEmpty();
    }
}
