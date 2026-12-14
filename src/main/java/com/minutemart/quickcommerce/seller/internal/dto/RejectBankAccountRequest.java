package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record RejectBankAccountRequest(
        @NotNull UUID bankAccountId,
        @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max = 500) @Pattern(regexp = "(?s)(?!.*[0-9]{6}).*") String reason) {}
