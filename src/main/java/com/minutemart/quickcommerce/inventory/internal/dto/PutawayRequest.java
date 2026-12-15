package com.minutemart.quickcommerce.inventory.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record PutawayRequest(
        @NotBlank @Size(max = 100) String idempotencyKey,
        @NotNull @Size(min = 1, max = 500) List<@Valid @NotNull Line> lines) {
    public record Line(@NotNull UUID receiptItemId, @NotNull UUID binId, @Positive long quantity) {}
}
