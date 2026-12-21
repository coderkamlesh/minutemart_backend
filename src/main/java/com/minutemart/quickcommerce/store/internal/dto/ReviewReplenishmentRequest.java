package com.minutemart.quickcommerce.store.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record ReviewReplenishmentRequest(@Size(max = 500) String reviewReason,
        @NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Decision> lines) {
    public record Decision(@NotNull UUID requestItemId, @NotNull Long approvedQuantity,
            @Size(max = 500) String decisionReason) {}
}
