package com.minutemart.quickcommerce.warehouse.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CreateSupplierReturnRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "[A-Za-z0-9._:-]+") String idempotencyKey,
        @NotNull UUID goodsReceiptId,
        @NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Line> lines) {

    public record Line(@NotNull UUID goodsReceiptItemId, @Positive int quantity,
            @NotBlank @Size(max = 500) String reason) {
    }
}
