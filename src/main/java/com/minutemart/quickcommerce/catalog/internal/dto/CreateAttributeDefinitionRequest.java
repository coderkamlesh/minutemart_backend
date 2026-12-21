package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.enums.AttributeDataType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateAttributeDefinitionRequest(
        @NotBlank(message = "Attribute name is required.")
        @Size(max = 100, message = "Attribute name must not exceed 100 characters.")
        String name,

        @NotNull(message = "Attribute data type is required.")
        AttributeDataType dataType,

        @Size(max = 32, message = "Unit must not exceed 32 characters.")
        String unit) {
}
