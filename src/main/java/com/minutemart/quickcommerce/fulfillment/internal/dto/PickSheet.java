package com.minutemart.quickcommerce.fulfillment.internal.dto;

import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

public record PickSheet(UUID taskId, PickStatus status, List<Line> allocations) {
    public PickSheet {
        allocations = List.copyOf(allocations);
    }

    @Builder
    public record Line(UUID allocationId, UUID skuId, UUID batchId, String batchNumber, UUID binId,
                       LocalDate expiryDate, long reservedPacks, long scannedPacks, boolean eligible) {}
}
