package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

public record VerifyBankAccountRequest(
        @NotNull UUID bankAccountId,
        @NotNull @PositiveOrZero Long version,
        @NotNull UUID documentId,
        @NotBlank @Pattern(regexp = "[0-9]{6,20}") String accountNumber) {

    @Override
    public String toString() {
        return "VerifyBankAccountRequest[redacted]";
    }
}
