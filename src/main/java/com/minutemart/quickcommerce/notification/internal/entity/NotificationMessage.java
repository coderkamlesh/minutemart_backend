package com.minutemart.quickcommerce.notification.internal.entity;

import com.minutemart.quickcommerce.notification.internal.enums.NotificationChannel;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationMilestone;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "notification_message", schema = "notification")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationMessage {
    private static final int MAX_ATTEMPTS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "order_id", updatable = false)
    private UUID orderId;
    @Enumerated(EnumType.STRING)
    @Column(updatable = false, length = 32)
    private NotificationMilestone milestone;
    @Column(updatable = false, length = 32)
    private String recipient;
    @Enumerated(EnumType.STRING)
    @Column(updatable = false, length = 16)
    private NotificationChannel channel;
    @Column(updatable = false)
    private String body;
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private NotificationStatus status;
    private int attempts;
    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
    @Column(name = "sent_at")
    private Instant sentAt;

    public NotificationMessage(UUID orderId, NotificationMilestone milestone, String recipient,
                               NotificationChannel channel, String body, Instant now) {
        this.orderId = orderId;
        this.milestone = milestone;
        this.recipient = recipient;
        this.channel = channel;
        this.body = body;
        status = NotificationStatus.PENDING;
        nextAttemptAt = now;
        createdAt = now;
    }

    public void sent(Instant now) {
        status = NotificationStatus.SENT;
        sentAt = now;
        nextAttemptAt = null;
    }

    public void retry(Instant now) {
        attempts++;
        if (attempts >= MAX_ATTEMPTS) {
            status = NotificationStatus.ABANDONED;
            nextAttemptAt = null;
            return;
        }
        nextAttemptAt = now.plus(Duration.ofMinutes(1L << (attempts - 1)));
    }
}
