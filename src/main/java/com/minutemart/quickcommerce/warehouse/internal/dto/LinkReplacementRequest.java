package com.minutemart.quickcommerce.warehouse.internal.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record LinkReplacementRequest(@NotNull UUID supplierReturnItemId,
        @NotNull UUID replacementReceiptItemId, @Positive int quantity) {
}
