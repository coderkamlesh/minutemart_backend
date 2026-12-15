package com.minutemart.quickcommerce.inventory.internal.dto;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record TransitLine(UUID transferId, UUID dispatchId, UUID dispatchItemId, UUID skuId,
        UUID batchId, long dispatchedQuantity, long outstandingQuantity, Instant dispatchedAt) {}
