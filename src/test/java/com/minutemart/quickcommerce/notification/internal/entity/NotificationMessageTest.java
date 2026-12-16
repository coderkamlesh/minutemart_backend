package com.minutemart.quickcommerce.notification.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.minutemart.quickcommerce.notification.internal.enums.NotificationChannel;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationMilestone;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationMessageTest {
    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

    private NotificationMessage message() {
        return new NotificationMessage(UUID.randomUUID(), NotificationMilestone.ORDER_CONFIRMED,
                "9000000000", NotificationChannel.LOG, "Order confirmed.", NOW);
    }

    @Test
    void startsPendingForImmediateDelivery() {
        var row = message();

        assertThat(row.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(row.getAttempts()).isZero();
        assertThat(row.getNextAttemptAt()).isEqualTo(NOW);
        assertThat(row.getSentAt()).isNull();
    }

    @Test
    void successStopsFurtherAttempts() {
        var row = message();

        row.sent(NOW.plusSeconds(30));

        assertThat(row.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(row.getSentAt()).isEqualTo(NOW.plusSeconds(30));
        assertThat(row.getNextAttemptAt()).isNull();
    }

    @Test
    void failuresBackOffAndAbandonAfterFiveAttempts() {
        var row = message();
        long[] minutes = {1, 2, 4, 8};

        for (int attempt = 1; attempt <= 4; attempt++) {
            row.retry(NOW);
            assertThat(row.getAttempts()).isEqualTo(attempt);
            assertThat(row.getStatus()).isEqualTo(NotificationStatus.PENDING);
            assertThat(row.getNextAttemptAt()).isEqualTo(NOW.plusSeconds(minutes[attempt - 1] * 60));
        }

        row.retry(NOW);
        assertThat(row.getAttempts()).isEqualTo(5);
        assertThat(row.getStatus()).isEqualTo(NotificationStatus.ABANDONED);
        assertThat(row.getNextAttemptAt()).isNull();
    }
}
