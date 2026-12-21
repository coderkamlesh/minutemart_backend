package com.minutemart.quickcommerce.inventory.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/** Internal confirmed allocation lookup. Callers authorize the assigned keeper first. */
public interface PickAllocationApi {
    @Builder
    record Allocation(UUID allocationId, UUID skuId, UUID batchId, String batchNumber, UUID binId,
                      long reservedPacks, LocalDate expiryDate, boolean eligible) {}

    /** An empty result cannot authorize picking. */
    List<Allocation> confirmed(UUID storeId, UUID orderId, UUID reservationId);
}
