package com.minutemart.quickcommerce.delivery.internal.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TripStartRequest(@NotNull UUID operationId) {}
