package com.minutemart.quickcommerce.seller.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.Builder;

public record PreparePurchaseCommand(UUID sellerId, List<Line> lines) {
    public PreparePurchaseCommand {
        Objects.requireNonNull(sellerId, "Seller ID is required.");
        lines = List.copyOf(lines);
    }

    @Builder
    public record Line(UUID listingId, UUID skuId, long listingVersion, int orderedQuantity,
            BigDecimal expectedUnitPrice) {}
}
