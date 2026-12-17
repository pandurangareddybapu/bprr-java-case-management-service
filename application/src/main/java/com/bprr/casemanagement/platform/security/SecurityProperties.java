package com.bprr.casemanagement.platform.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * {@code app.security.*}
 *
 * @param mode       {@code jwt} (default): validate OAuth2 bearer tokens, e.g. from Keycloak.
 *                   {@code basic}: HTTP Basic with the {@code users} below, for local runs only.
 * @param rolesClaim JWT claim holding roles when the token is not from Keycloak
 * @param users      users for {@code basic} mode
 */
@ConfigurationProperties("app.security")
public record SecurityProperties(
        @DefaultValue("jwt") Mode mode,
        @DefaultValue("roles") String rolesClaim,
        @DefaultValue List<LocalUser> users) {

    public enum Mode { JWT, BASIC }

    public record LocalUser(String username, String password, List<String> roles) {
    }
}
