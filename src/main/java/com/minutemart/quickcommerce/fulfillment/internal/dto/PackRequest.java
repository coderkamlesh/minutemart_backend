package com.minutemart.quickcommerce.fulfillment.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record PackRequest(@NotNull UUID operationId, @NotBlank @Size(max = 100) String packageCode) {
    public PackRequest {
        if (packageCode != null) {
            packageCode = packageCode.strip();
        }
    }
}
