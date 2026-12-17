package com.bprr.casemanagement.notifications.infrastructure;

import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.domain.NotificationPreference;
import com.bprr.casemanagement.notifications.domain.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {

    List<NotificationPreference> findByUsername(String username);

    Optional<NotificationPreference> findByUsernameAndTypeAndChannel(String username, NotificationType type,
                                                                     NotificationChannel channel);
}
