package com.minutemart.quickcommerce.order.events;

import java.util.UUID;

public record OrderConfirmed(UUID orderId, UUID customerId, UUID storeId, UUID reservationId) {
}
