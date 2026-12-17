package com.bprr.casemanagement.notifications.infrastructure;

import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.domain.NotificationTemplate;
import com.bprr.casemanagement.notifications.domain.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, Long> {

    Optional<NotificationTemplate> findByTypeAndChannelAndLanguage(NotificationType type, NotificationChannel channel,
                                                                    String language);

    List<NotificationTemplate> findAllByOrderByTypeAscChannelAscLanguageAsc();
}
