package com.minutemart.quickcommerce.fulfillment.internal.dto;

import java.util.UUID;
import lombok.Builder;

@Builder
public record PickClaim(UUID orderId, UUID storeId, UUID reservationId, UUID taskId, UUID accountId) {
}
