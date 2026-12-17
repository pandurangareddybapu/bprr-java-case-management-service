package com.bprr.casemanagement.notifications.infrastructure;

import com.bprr.casemanagement.notifications.application.NotificationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * The notification module's own thread pool, so slow mail servers never hold up other async work.
 * With {@code app.notifications.executor.async=false} listeners run on the publishing thread (used by tests).
 */
@Configuration(proxyBeanMethods = false)
class NotificationExecutorConfiguration {

    static final String EXECUTOR = "notificationExecutor";

    @Bean(name = EXECUTOR)
    TaskExecutor notificationExecutor(NotificationProperties properties) {
        var settings = properties.executor();
        if (!settings.async()) {
            return new SyncTaskExecutor();
        }
        var executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("notify-");
        executor.setCorePoolSize(settings.coreSize());
        executor.setMaxPoolSize(settings.maxSize());
        executor.setQueueCapacity(settings.queueCapacity());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }
}
