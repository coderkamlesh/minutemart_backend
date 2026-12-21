package com.minutemart.quickcommerce.store.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelReplenishmentRequest(@NotBlank @Size(max = 500) String reason) {}
