package com.bprr.casemanagement.notifications.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * {@code app.notifications.*}
 *
 * @param emailEnabled    also send notifications by email (needs {@code spring.mail.host})
 * @param emailFrom       sender address
 * @param emailUserDomain usernames without "@" are mailed at {@code username@emailUserDomain}
 * @param language        template language to use (falls back to {@code en})
 * @param baseUrl         used to build {@code {{caseUrl}}} links in messages
 */
@ConfigurationProperties("app.notifications")
public record NotificationProperties(
        @DefaultValue("false") boolean emailEnabled,
        @DefaultValue("case-management@localhost") String emailFrom,
        @DefaultValue("localhost") String emailUserDomain,
        @DefaultValue("en") String language,
        @DefaultValue("http://localhost:8080") String baseUrl,
        @DefaultValue Executor executor,
        @DefaultValue Retry retry) {

    /**
     * The notification thread pool.
     *
     * @param async false runs listeners on the publishing thread (for tests)
     */
    public record Executor(@DefaultValue("true") boolean async, @DefaultValue("2") int coreSize,
                           @DefaultValue("8") int maxSize, @DefaultValue("500") int queueCapacity) {
    }

    /**
     * Email retries with exponential backoff: the n-th retry waits firstDelay × multiplier^(n−1), at most maxDelay.
     *
     * @param maxAttempts attempts before a delivery is GAVE_UP (including the first)
     */
    public record Retry(@DefaultValue("true") boolean enabled, @DefaultValue("0 * * * * *") String cron,
                        @DefaultValue("5") int maxAttempts, @DefaultValue("1m") Duration firstDelay,
                        @DefaultValue("2.0") double multiplier, @DefaultValue("1h") Duration maxDelay) {
    }
}
