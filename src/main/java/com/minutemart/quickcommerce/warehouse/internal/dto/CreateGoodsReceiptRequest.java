package com.minutemart.quickcommerce.warehouse.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

public record CreateGoodsReceiptRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "[A-Za-z0-9._:-]+") String idempotencyKey,
        @NotNull UUID purchaseOrderId,
        @NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Line> lines) {

    @Builder
    public record Line(@NotNull UUID purchaseOrderItemId,
            @NotBlank @Size(max = 80) String batchNumber,
            LocalDate manufacturedAt, LocalDate expiryDate, @Positive int receivedQuantity) {
        public Line {
            batchNumber = batchNumber == null ? null : batchNumber.strip();
        }
    }
}
