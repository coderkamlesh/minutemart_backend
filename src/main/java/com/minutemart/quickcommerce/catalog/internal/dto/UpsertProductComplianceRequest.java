package com.minutemart.quickcommerce.catalog.internal.dto;

import jakarta.validation.constraints.Size;
import java.util.Map;
import lombok.Builder;

@Builder
public record UpsertProductComplianceRequest(
        @Size(max = 100, message = "License number must not exceed 100 characters.")
        String licenseNumber,

        @Size(max = 4000, message = "Ingredients must not exceed 4000 characters.")
        String ingredients,

        @Size(max = 500, message = "Allergens must not exceed 500 characters.")
        String allergens,

        Map<String, String> nutritionalInformation,

        @Size(max = 500, message = "Storage instructions must not exceed 500 characters.")
        String storageInstructions,

        @Size(max = 500, message = "Warnings must not exceed 500 characters.")
        String warnings) {
}
