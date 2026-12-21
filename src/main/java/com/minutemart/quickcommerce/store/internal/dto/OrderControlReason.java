package com.minutemart.quickcommerce.store.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrderControlReason(@NotBlank @Size(max = 500) String reason) {}
