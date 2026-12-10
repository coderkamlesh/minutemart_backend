package com.minutemart.quickcommerce.catalog.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record UpsertSkuAttributesRequest(
        @NotEmpty(message = "At least one attribute value is required.")
        List<@Valid AttributeValueEntry> attributes) {

    public record AttributeValueEntry(
            @NotNull(message = "Attribute ID is required.")
            UUID attributeId,

            @NotBlank(message = "Attribute value is required.")
            @Size(max = 255, message = "Attribute value must not exceed 255 characters.")
            String value) {
    }
}
