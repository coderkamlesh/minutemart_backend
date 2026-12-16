package com.minutemart.quickcommerce.delivery.internal.dto;

import com.minutemart.quickcommerce.delivery.internal.enums.TripFailureReason;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TripFailureRequest(@NotNull UUID operationId, @NotNull TripFailureReason reason) {}
