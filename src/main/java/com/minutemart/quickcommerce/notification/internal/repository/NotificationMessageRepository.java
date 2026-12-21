package com.minutemart.quickcommerce.notification.internal.repository;

import com.minutemart.quickcommerce.notification.internal.entity.NotificationMessage;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationChannel;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationMilestone;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationMessageRepository extends JpaRepository<NotificationMessage, UUID> {
    boolean existsByOrderIdAndMilestoneAndRecipientAndChannel(UUID orderId, NotificationMilestone milestone,
            String recipient, NotificationChannel channel);

    List<NotificationMessage> findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(
            NotificationStatus status, Instant now);

    @Modifying
    @Query(value = """
            INSERT INTO notification.notification_message
                (id, order_id, milestone, recipient, channel, body, status, attempts, next_attempt_at, created_at)
            VALUES (:id, :orderId, :milestone, :recipient, :channel, :body, 'PENDING', 0, :now, :now)
            ON CONFLICT (order_id, milestone, recipient, channel) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("orderId") UUID orderId,
            @Param("milestone") String milestone, @Param("recipient") String recipient,
            @Param("channel") String channel, @Param("body") String body, @Param("now") Instant now);

    @Modifying
    @Query("delete from NotificationMessage m where m.status in :statuses and m.createdAt < :before")
    int deleteOlderThan(@Param("statuses") Collection<NotificationStatus> statuses,
            @Param("before") Instant before);
}
