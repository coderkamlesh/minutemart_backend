package com.minutemart.quickcommerce.fulfillment.internal.dto;

import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import java.time.Instant;
import java.util.UUID;

public record PickTaskView(UUID taskId, UUID orderId, PickStatus status, Instant deadline) {
}
