package com.minutemart.quickcommerce.warehouse.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;

/** One completed physical allocation. Quantity and unit cost are per catalog pack. */
@Builder
public record GoodsPutAwayEvent(
        UUID putawayItemId, UUID warehouseId, UUID binId, UUID skuId, UUID sellerId,
        String batchNumber, LocalDate manufactureDate, LocalDate expiryDate,
        BigDecimal unitCost, String currency, BigDecimal packVolumeM3,
        int quantity, UUID performedBy, Instant occurredAt) {
}
