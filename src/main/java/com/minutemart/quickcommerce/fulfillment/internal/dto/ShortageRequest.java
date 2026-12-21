package com.minutemart.quickcommerce.fulfillment.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ShortageRequest(@NotNull UUID operationId, @NotNull UUID allocationId, @Positive long missingPacks,
                              @NotBlank @Size(max = 500) String reason) {}
