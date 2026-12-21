package com.minutemart.quickcommerce.fulfillment.internal.dto;

import java.util.UUID;
import lombok.Builder;

@Builder
public record PickOperation(UUID operationId, UUID allocationId, UUID skuId, UUID batchId,
                            UUID binId, long quantity, String reason) {
    public static PickOperation scan(ScanRequest input) {
        return new PickOperation(input.operationId(), input.allocationId(), input.skuId(),
                input.batchId(), input.binId(), input.quantity(), null);
    }

    public static PickOperation shortage(ShortageRequest input) {
        return new PickOperation(input.operationId(), input.allocationId(), null,
                null, null, input.missingPacks(), input.reason());
    }

    public boolean shortage() {
        return reason != null;
    }
}
