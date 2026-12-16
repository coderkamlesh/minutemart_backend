package com.minutemart.quickcommerce.delivery.internal.dto;

import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record PartnerStatusRequest(@NotNull PartnerStatus status, @NotNull @PositiveOrZero Long version) {}
