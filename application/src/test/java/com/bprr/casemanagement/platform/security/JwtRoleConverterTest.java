package com.bprr.casemanagement.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JwtRoleConverterTest {

    private final JwtRoleConverter converter = new JwtRoleConverter("roles");

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("user-id-123");
    }

    @Test
    void readsKeycloakRealmRolesAndUsername() {
        var auth = converter.convert(token()
                .claim("preferred_username", "alice")
                .claim("realm_access", Map.of("roles", List.of("case_worker", "offline_access")))
                .build());

        assertThat(auth.getName()).isEqualTo("alice");
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_CASE_WORKER", "ROLE_OFFLINE_ACCESS");
    }

    @Test
    void readsPlainRolesClaimAndFallsBackToSubject() {
        var auth = converter.convert(token().claim("roles", List.of("SUPERVISOR")).build());

        assertThat(auth.getName()).isEqualTo("user-id-123");
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_SUPERVISOR");
    }

    @Test
    void tokenWithoutRolesHasNoAuthorities() {
        assertThat(converter.convert(token().claim("scope", "openid").build()).getAuthorities()).isEmpty();
    }
}
