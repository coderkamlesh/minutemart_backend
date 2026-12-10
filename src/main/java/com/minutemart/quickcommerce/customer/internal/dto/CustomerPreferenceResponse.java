package com.minutemart.quickcommerce.customer.internal.dto;

import com.minutemart.quickcommerce.customer.internal.entity.CustomerPreference;
import com.minutemart.quickcommerce.customer.internal.enums.DietaryPreference;
import java.time.Instant;
import java.util.List;

public record CustomerPreferenceResponse(
        String preferredLanguage,
        boolean marketingOptIn,
        List<DietaryPreference> dietaryPreferences,
        Instant updatedAt) {

    public static CustomerPreferenceResponse from(CustomerPreference preference) {
        return new CustomerPreferenceResponse(
                preference.getPreferredLanguage(),
                preference.isMarketingOptIn(),
                preference.getDietaryPreferences(),
                preference.getUpdatedAt());
    }

    public static CustomerPreferenceResponse defaults() {
        return new CustomerPreferenceResponse(
                CustomerPreference.DEFAULT_LANGUAGE,
                false,
                List.of(),
                null);
    }
}
