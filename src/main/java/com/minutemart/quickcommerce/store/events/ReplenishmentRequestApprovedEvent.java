package com.minutemart.quickcommerce.store.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/** Final transfer authorization. Only positive decisions are included; quantities are catalog packs. */
@Builder
public record ReplenishmentRequestApprovedEvent(
        UUID requestId, String requestNumber, long requestVersion, UUID warehouseId, UUID storeId,
        String priority, UUID reviewedBy, Instant reviewedAt, List<Line> lines) {

    public ReplenishmentRequestApprovedEvent {
        lines = List.copyOf(lines);
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("An approval requires at least one approved line.");
        }
    }

    @Builder
    public record Line(UUID requestItemId, int lineNumber, UUID skuId, String storageType,
            long requestedQuantity, long approvedQuantity) {
        public Line {
            if (approvedQuantity <= 0 || approvedQuantity > requestedQuantity) {
                throw new IllegalArgumentException("Approved packs must be positive and within the requested quantity.");
            }
        }
    }
}
