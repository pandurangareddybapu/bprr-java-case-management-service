package com.bprr.casemanagement.platform.security;

import com.bprr.casemanagement.shared.CurrentUser;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** {@link CurrentUser} read from the Spring Security context. */
@Component
public class SecurityContextCurrentUser implements CurrentUser {

    @Override
    public String username() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return SYSTEM;
        }
        return auth.getName();
    }
}
