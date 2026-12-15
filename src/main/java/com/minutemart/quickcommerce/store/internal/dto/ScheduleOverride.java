package com.minutemart.quickcommerce.store.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ScheduleOverride(@NotNull @Valid OperatingWindow window,
        @NotBlank @Size(max = 500) String reason) {}
