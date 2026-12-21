package com.minutemart.quickcommerce.inventory.internal.dto;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Cumulative bin totals are monotonic even when publications arrive out of order. */
public record TransferDispatchedEvent(UUID warehouseId, UUID dispatchId, UUID actor, Map<UUID, BigDecimal> totals) {
    public TransferDispatchedEvent {
        totals = Map.copyOf(totals);
    }
}
