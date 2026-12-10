package com.minutemart.quickcommerce.customer.internal.dto;

import com.minutemart.quickcommerce.customer.internal.enums.DietaryPreference;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record UpdatePreferenceRequest(
        @NotBlank(message = "Preferred language is required.")
        @Pattern(
                regexp = "^[a-z]{2}(-[A-Z]{2})?$",
                message = "Preferred language must be a valid language code such as 'en' or 'en-IN'.")
        String preferredLanguage,

        @NotNull(message = "Marketing opt-in flag is required.")
        Boolean marketingOptIn,

        @NotNull(message = "Dietary preferences list is required.")
        List<@NotNull(message = "Dietary preference value cannot be null.") DietaryPreference> dietaryPreferences) {
}
