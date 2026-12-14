package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.enums.OwnershipTransferPoint;
import com.minutemart.quickcommerce.seller.internal.enums.PaymentDueBasis;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import lombok.Builder;

@Builder
public record AgreementTerms(
        @NotNull @Min(0) @Max(365) Integer paymentCycleDays,
        @NotNull PaymentDueBasis paymentDueBasis,
        @NotNull OwnershipTransferPoint ownershipTransferPoint,
        @NotNull LocalDate effectiveFrom,
        @NotNull LocalDate effectiveUntil) {}
