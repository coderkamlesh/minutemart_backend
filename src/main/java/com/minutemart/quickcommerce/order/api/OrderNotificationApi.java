package com.minutemart.quickcommerce.order.api;

import java.util.Optional;
import java.util.UUID;

/** Recipient resolution for transactional milestones. Never accept a recipient from a request body. */
public interface OrderNotificationApi {
    record Recipient(String name, String phone) {}

    Optional<Recipient> recipient(UUID orderId);
}
