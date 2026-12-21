package com.minutemart.quickcommerce.catalog.events;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SkuStatusChangedEvent(
        UUID skuId,
        UUID productId,
        String skuCode,
        String previousStatus,
        String newStatus,
        Instant occurredAt) {
}
