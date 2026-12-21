package com.minutemart.quickcommerce.inventory.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record Suggestion(UUID id, UUID warehouseId, UUID skuId, long reorderLevel, long maximumStockLevel,
                         long availableQuantity, long incomingQuantity, long suggestedQuantity, String status,
                         UUID replenishmentRequestId, long version) {
    public record Selection(@NotNull UUID id, @Min(0) long version) {}
    public record Conversion(@NotNull @Size(min = 1, max = 500) List<@Valid @NotNull Selection> selections) {}
}
