package com.minutemart.quickcommerce.fulfillment.internal.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record RemovalRequest(@NotNull UUID operationId) {}
