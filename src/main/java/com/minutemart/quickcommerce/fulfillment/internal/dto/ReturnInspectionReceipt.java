package com.minutemart.quickcommerce.fulfillment.internal.dto;

import com.minutemart.quickcommerce.fulfillment.internal.enums.ReturnOutcome;
import com.minutemart.quickcommerce.fulfillment.internal.enums.ReturnStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReturnInspectionReceipt(UUID packageId, UUID orderId, ReturnStatus status,
        UUID operationId, UUID inspectedBy, Instant inspectedAt, List<Line> lines) {
    public ReturnInspectionReceipt {
        lines = List.copyOf(lines);
    }

    public record Line(UUID id, UUID packageItemId, ReturnOutcome outcome, long quantity, UUID binId) {}
}
