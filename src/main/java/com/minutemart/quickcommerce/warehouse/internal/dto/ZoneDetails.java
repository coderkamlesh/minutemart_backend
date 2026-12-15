package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.catalog.api.StorageType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ZoneDetails(@NotBlank @Size(max = 150) String name, @NotNull StorageType storageType) {
}
