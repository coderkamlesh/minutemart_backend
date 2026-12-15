package com.minutemart.quickcommerce.warehouse.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.Locale;

public record CreateBinRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,31}") String binCode,
        @NotNull @Valid BinDetails details) {
    public String normalizedCode() {
        return binCode.toUpperCase(Locale.ROOT);
    }
}
