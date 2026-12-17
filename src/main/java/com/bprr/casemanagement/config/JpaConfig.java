package com.bprr.casemanagement.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.time.Clock;
import java.util.Optional;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class JpaConfig {

    /**
     * Who is making the change. Until Spring Security is added this is always "system";
     * afterwards it should read the user from the SecurityContext.
     */
    @Bean
    AuditorAware<String> auditorAware() {
        return () -> Optional.of("system");
    }

    /** A single clock for the whole application, so tests can fix the time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
