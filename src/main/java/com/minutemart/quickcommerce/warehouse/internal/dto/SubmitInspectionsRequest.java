package com.minutemart.quickcommerce.warehouse.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record SubmitInspectionsRequest(
        @NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Line> lines) {

    public record Line(@NotNull UUID goodsReceiptItemId, @NotNull Integer acceptedQuantity,
            @NotNull Integer rejectedQuantity, @Size(max = 500) String rejectionReason) {
    }
}
