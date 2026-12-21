package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentPriority;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record ReplenishmentDraft(@NotNull ReplenishmentPriority priority,
        @NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Line> lines) {
    public record Line(@NotNull UUID skuId, @Positive long requestedQuantity) {}
}
