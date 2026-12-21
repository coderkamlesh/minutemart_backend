package com.minutemart.quickcommerce.notification.internal.service;

import com.minutemart.quickcommerce.notification.internal.entity.NotificationMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class NotificationSender {
    void send(NotificationMessage message) {
        // No external provider is configured. The log sender proves the outbox without delivery.
        log.info("Notification {} for order {} queued on {}", message.getMilestone(),
                message.getOrderId(), message.getChannel());
    }
}
