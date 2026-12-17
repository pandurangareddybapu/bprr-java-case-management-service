package com.bprr.casemanagement.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.notifications.*}
 *
 * @param emailEnabled    also send each notification by email (needs {@code spring.mail.host})
 * @param emailFrom       sender address
 * @param emailUserDomain usernames without "@" are mailed at {@code username@emailUserDomain}
 */
@ConfigurationProperties("app.notifications")
public record NotificationProperties(
        @DefaultValue("false") boolean emailEnabled,
        @DefaultValue("case-management@localhost") String emailFrom,
        @DefaultValue("localhost") String emailUserDomain) {
}
