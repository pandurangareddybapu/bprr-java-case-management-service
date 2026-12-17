package com.bprr.casemanagement.platform.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns a JWT into an authentication with {@code ROLE_*} authorities.
 * <p>
 * Roles are read from Keycloak's {@code realm_access.roles} claim and from a plain
 * top-level claim (default {@code roles}) used by other identity providers.
 * The username is {@code preferred_username}, falling back to {@code sub}.
 */
public class JwtRoleConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final String rolesClaim;

    public JwtRoleConverter(String rolesClaim) {
        this.rolesClaim = rolesClaim;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        if (jwt.getClaim("realm_access") instanceof Map<?, ?> realmAccess
                && realmAccess.get("roles") instanceof Collection<?> roles) {
            roles.forEach(role -> authorities.add(toAuthority(role)));
        }
        if (jwt.getClaim(rolesClaim) instanceof Collection<?> roles) {
            roles.forEach(role -> authorities.add(toAuthority(role)));
        }
        String username = jwt.getClaimAsString("preferred_username");
        return new JwtAuthenticationToken(jwt, List.copyOf(authorities), username != null ? username : jwt.getSubject());
    }

    private static GrantedAuthority toAuthority(Object role) {
        return new SimpleGrantedAuthority("ROLE_" + role.toString().toUpperCase());
    }
}
