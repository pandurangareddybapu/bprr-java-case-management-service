package com.bprr.casemanagement.notifications.infrastructure;

import com.bprr.casemanagement.notifications.domain.NotificationTrigger;
import com.bprr.casemanagement.notifications.domain.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationTriggerRepository extends JpaRepository<NotificationTrigger, Long> {

    Optional<NotificationTrigger> findByType(NotificationType type);

    List<NotificationTrigger> findAllByOrderByTypeAsc();
}
