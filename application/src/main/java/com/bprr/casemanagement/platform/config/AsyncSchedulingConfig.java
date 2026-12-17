package com.bprr.casemanagement.platform.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables {@code @Async} (email sending) and {@code @Scheduled} (SLA escalation).
 * With {@code spring.threads.virtual.enabled=true} both run on virtual threads.
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncSchedulingConfig {
}
