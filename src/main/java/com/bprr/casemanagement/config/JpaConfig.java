package com.bprr.casemanagement.config;

import com.bprr.casemanagement.security.CurrentUser;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.time.Clock;
import java.util.Optional;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class JpaConfig {

    /** Records the logged-in user as createdBy/updatedBy; background jobs are recorded as "system". */
    @Bean
    AuditorAware<String> auditorAware() {
        return () -> Optional.of(CurrentUser.username());
    }

    /** A single clock for the whole application, so tests can fix the time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
