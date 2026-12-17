package com.bprr.casemanagement.platform.security;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.bprr.casemanagement.shared.CurrentUser;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** {@link CurrentUser} read from the Spring Security context. */
@Component
public class SecurityContextCurrentUser implements CurrentUser {

    private final SecurityProperties properties;

    public SecurityContextCurrentUser(SecurityProperties properties) {
        this.properties = properties;
    }

    @Override
    public String username() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return SYSTEM;
        }
        return auth.getName();
    }

    /**
     * The JWT's {@code groups} claim, or the configured groups of a basic-mode user. Keycloak sends full
     * paths such as {@code /Claims}; only the last part is kept, so it can be matched with team names.
     */
    @Override
    public Set<String> groups() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            return groupsOf(jwt.getToken().getClaim("groups"));
        }
        if (auth == null || auth instanceof AnonymousAuthenticationToken) {
            return Set.of();
        }
        // basic mode: groups configured with the local user
        return properties.users().stream().filter(u -> u.username().equals(auth.getName())).findFirst()
                .map(u -> groupsOf(u.groupsOrEmpty())).orElse(Set.of());
    }

    static Set<String> groupsOf(Object claim) {
        if (!(claim instanceof Collection<?> values)) {
            return Set.of();
        }
        Set<String> groups = new LinkedHashSet<>();
        for (Object value : values) {
            String group = String.valueOf(value).strip();
            int slash = group.lastIndexOf('/');
            group = slash >= 0 ? group.substring(slash + 1) : group;
            if (!group.isEmpty()) {
                groups.add(group);
            }
        }
        return Set.copyOf(groups);
    }

    @Override
    public boolean hasRole(String role) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return false;
        }
        String authority = "ROLE_" + role;
        return auth.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }
}
