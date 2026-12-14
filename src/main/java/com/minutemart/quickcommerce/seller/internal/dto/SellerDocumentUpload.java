package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Locale;

public record SellerDocumentUpload(
        @NotBlank @Size(max = 128) String idempotencyKey,
        @Size(max = 80) String documentNumber,
        Instant expiresAt) {

    public SellerDocumentUpload {
        idempotencyKey = idempotencyKey == null ? null : idempotencyKey.strip();
        documentNumber = documentNumber == null || documentNumber.isBlank()
                ? null : documentNumber.strip().toUpperCase(Locale.ROOT);
    }
}
