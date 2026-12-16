package com.minutemart.quickcommerce.notification.internal.service;

import com.minutemart.quickcommerce.notification.internal.enums.NotificationChannel;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationMilestone;
import com.minutemart.quickcommerce.notification.internal.repository.NotificationMessageRepository;
import com.minutemart.quickcommerce.order.api.OrderNotificationApi;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationIntake {
    private final OrderNotificationApi orders;
    private final NotificationMessageRepository messages;

    @Transactional
    public void record(UUID orderId, NotificationMilestone milestone) {
        var recipient = orders.recipient(orderId).orElse(null);
        if (recipient == null || recipient.phone() == null || recipient.phone().isBlank()) {
            return;
        }
        messages.insertIfAbsent(UUID.randomUUID(), orderId, milestone.name(), recipient.phone(),
                NotificationChannel.LOG.name(), text(milestone), Instant.now());
    }

    private String text(NotificationMilestone milestone) {
        return switch (milestone) {
            case ORDER_CONFIRMED -> "Your MinuteMart order is confirmed.";
            case ORDER_READY -> "Your MinuteMart order is packed and ready for dispatch.";
            case REFUND_COMPLETED -> "Your MinuteMart refund has been completed.";
        };
    }
}
