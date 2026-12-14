package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import lombok.Builder;

@Builder
public record SellerAddressDetails(
        @NotNull SellerAddressType addressType,
        @NotBlank @Size(max = 255) String addressLine1,
        @Size(max = 255) String addressLine2,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Pattern(regexp = "[1-9][0-9]{5}") String postalCode,
        @Pattern(regexp = "IN") String countryCode) {

    public SellerAddressDetails {
        addressLine1 = clean(addressLine1);
        addressLine2 = clean(addressLine2);
        city = clean(city);
        state = clean(state);
        postalCode = clean(postalCode);
        countryCode = countryCode == null ? "IN" : countryCode.strip().toUpperCase(Locale.ROOT);
    }

    private static String clean(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
