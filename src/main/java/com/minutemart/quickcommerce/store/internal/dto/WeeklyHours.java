package com.minutemart.quickcommerce.store.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.util.List;

public record WeeklyHours(@NotNull @Size(min = 7, max = 7) List<@NotNull @Valid Day> days) {
    public record Day(@NotNull DayOfWeek dayOfWeek, @NotNull @Valid OperatingWindow window) {}
}
