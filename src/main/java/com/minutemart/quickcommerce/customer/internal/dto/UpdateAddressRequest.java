package com.minutemart.quickcommerce.customer.internal.dto;

import com.minutemart.quickcommerce.customer.api.AddressLabel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Builder;

@Builder
public record UpdateAddressRequest(
        @NotNull(message = "Address label is required.")
        AddressLabel label,

        @Size(max = 50, message = "Custom label must not exceed 50 characters.")
        String customLabel,

        @NotBlank(message = "Recipient name is required.")
        @Size(max = 100, message = "Recipient name must not exceed 100 characters.")
        String recipientName,

        @NotBlank(message = "Recipient phone is required.")
        @Pattern(regexp = "^[6-9]\\d{9}$", message = "Recipient phone must be a valid 10-digit Indian mobile number.")
        String recipientPhone,

        @NotBlank(message = "Address line 1 is required.")
        @Size(max = 255, message = "Address line 1 must not exceed 255 characters.")
        String addressLine1,

        @Size(max = 255, message = "Address line 2 must not exceed 255 characters.")
        String addressLine2,

        @Size(max = 255, message = "Landmark must not exceed 255 characters.")
        String landmark,

        @NotBlank(message = "City is required.")
        @Size(max = 100, message = "City must not exceed 100 characters.")
        String city,

        @NotBlank(message = "State is required.")
        @Size(max = 100, message = "State must not exceed 100 characters.")
        String state,

        @NotBlank(message = "Postal code is required.")
        @Pattern(regexp = "^[1-9]\\d{5}$", message = "Postal code must be a valid 6-digit Indian PIN code.")
        String postalCode,

        @Pattern(regexp = "^[A-Za-z]{2}$", message = "Country code must be a valid ISO 3166-1 alpha-2 code.")
        String countryCode,

        @NotNull(message = "Latitude is required.")
        @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90.")
        @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90.")
        BigDecimal latitude,

        @NotNull(message = "Longitude is required.")
        @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180.")
        @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180.")
        BigDecimal longitude,

        @Size(max = 500, message = "Delivery instructions must not exceed 500 characters.")
        String deliveryInstructions,

        Boolean isDefault) {
}
