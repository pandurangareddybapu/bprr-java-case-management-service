package com.bprr.casemanagement.notifications.infrastructure;

import com.bprr.casemanagement.notifications.domain.DeliveryStatus;
import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.domain.NotificationDelivery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface NotificationDeliveryRepository extends JpaRepository<NotificationDelivery, Long> {

    boolean existsByEventIdAndRecipientAndChannel(String eventId, String recipient, NotificationChannel channel);

    /** Email deliveries due for an attempt, oldest first. */
    @Query("""
            select d.id from NotificationDelivery d
            where d.channel = com.bprr.casemanagement.notifications.domain.NotificationChannel.EMAIL
              and d.status in (com.bprr.casemanagement.notifications.domain.DeliveryStatus.PENDING,
                               com.bprr.casemanagement.notifications.domain.DeliveryStatus.FAILED)
              and d.nextAttemptAt <= :now
            order by d.nextAttemptAt""")
    List<Long> findDueIds(Instant now, Pageable pageable);

    @Query("""
            select d from NotificationDelivery d
            where (:status is null or d.status = :status)
              and (:channel is null or d.channel = :channel)
              and (:recipient is null or d.recipient = :recipient)
              and (:caseId is null or d.caseId = :caseId)""")
    Page<NotificationDelivery> search(DeliveryStatus status, NotificationChannel channel, String recipient,
                                      Long caseId, Pageable pageable);
}
