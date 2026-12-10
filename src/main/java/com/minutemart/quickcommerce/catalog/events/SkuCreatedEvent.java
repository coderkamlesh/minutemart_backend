package com.minutemart.quickcommerce.catalog.events;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SkuCreatedEvent(
        UUID skuId,
        UUID productId,
        String skuCode,
        String name,
        String storageType,
        boolean perishable,
        Instant occurredAt) {
}
