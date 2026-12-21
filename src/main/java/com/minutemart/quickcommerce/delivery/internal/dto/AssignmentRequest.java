package com.minutemart.quickcommerce.delivery.internal.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

public record AssignmentRequest(@NotNull UUID partnerId, @NotNull UUID operationId,
        @PositiveOrZero Long expectedVersion) {}
