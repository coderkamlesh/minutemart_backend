package com.minutemart.quickcommerce.warehouse.internal.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

public record RecordCreditNoteRequest(@NotNull UUID supplierReturnItemId,
        @NotBlank @Size(max = 100) String reference, @Positive int quantity,
        @NotNull @Positive @Digits(integer = 24, fraction = 2) BigDecimal amount) {
    public RecordCreditNoteRequest {
        reference = reference == null ? null : reference.strip().toUpperCase(Locale.ROOT);
    }
}
