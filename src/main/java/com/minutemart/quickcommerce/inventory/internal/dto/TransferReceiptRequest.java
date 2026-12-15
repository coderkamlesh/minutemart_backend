package com.minutemart.quickcommerce.inventory.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

public record TransferReceiptRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "[A-Za-z0-9._:-]+") String idempotencyKey,
        @NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Line> lines) {
    @Builder
    public record Line(@NotNull UUID dispatchItemId, long acceptedQuantity, long damagedQuantity,
            long shortageQuantity, @Size(max = 500) String reason) {}
}
