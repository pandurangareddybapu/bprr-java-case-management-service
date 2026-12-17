package com.bprr.casemanagement.platform.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Stops the application at start-up when a shared environment (sit, uat, prod) is configured with
 * settings meant only for a developer machine, and warns about settings that only work on one instance.
 */
@Component
class EnvironmentSafetyCheck {

    private static final Logger log = LoggerFactory.getLogger(EnvironmentSafetyCheck.class);
    static final Set<String> SHARED_ENVIRONMENTS = Set.of("sit", "uat", "prod");

    EnvironmentSafetyCheck(Environment environment) {
        var problems = problems(environment);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Unsafe configuration for profile(s) "
                    + Arrays.toString(environment.getActiveProfiles()) + ": " + String.join("; ", problems));
        }
        if (isShared(environment) && "local".equalsIgnoreCase(environment.getProperty("app.storage.provider", "local"))) {
            log.warn("Documents are stored on local disk: only one instance can run. Use S3 or MinIO to scale out.");
        }
    }

    static List<String> problems(Environment env) {
        List<String> problems = new ArrayList<>();
        if (!isShared(env)) {
            return problems;
        }
        if (env.matchesProfiles("local")) {
            problems.add("the 'local' profile cannot be combined with sit, uat or prod");
        }
        if ("basic".equalsIgnoreCase(env.getProperty("app.security.mode", "jwt"))) {
            problems.add("app.security.mode=basic (demo users) is for local runs only; use jwt");
        }
        String url = env.getProperty("spring.datasource.url", "").toLowerCase(Locale.ROOT);
        if (url.startsWith("jdbc:h2:")) {
            problems.add("an in-memory H2 database loses all data on restart; set DB_URL to PostgreSQL");
        }
        return problems;
    }

    private static boolean isShared(Environment env) {
        return Arrays.stream(env.getActiveProfiles()).anyMatch(p -> SHARED_ENVIRONMENTS.contains(p.toLowerCase(Locale.ROOT)));
    }
}
