package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

public record UpdateBankAccountRequest(
        @NotNull UUID bankAccountId,
        @NotNull @PositiveOrZero Long version,
        @NotNull @Valid BankAccountDetails details) {}
