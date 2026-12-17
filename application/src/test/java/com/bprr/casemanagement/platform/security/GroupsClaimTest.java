package com.bprr.casemanagement.platform.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GroupsClaimTest {

    @Test
    void keepsTheLastPartOfKeycloakGroupPaths() {
        assertThat(SecurityContextCurrentUser.groupsOf(List.of("/Claims", "/Region/North/Complaints", "Plain", " ", "")))
                .containsExactlyInAnyOrder("Claims", "Complaints", "Plain");
    }

    @Test
    void ignoresAMissingOrMalformedClaim() {
        assertThat(SecurityContextCurrentUser.groupsOf(null)).isEmpty();
        assertThat(SecurityContextCurrentUser.groupsOf("not-a-list")).isEmpty();
    }
}
