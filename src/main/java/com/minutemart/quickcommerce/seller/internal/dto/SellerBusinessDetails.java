package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import lombok.Builder;

@Builder
public record SellerBusinessDetails(
        @NotBlank @Size(max = 200) String legalName,
        @NotBlank @Size(max = 120) String displayName,
        @NotNull SellerType sellerType,
        @Pattern(regexp = "[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][0-9A-Z]Z[0-9A-Z]") String gstNumber,
        @Pattern(regexp = "[A-Z]{5}[0-9]{4}[A-Z]") String panNumber,
        @Email @Size(max = 254) String contactEmail,
        @Pattern(regexp = "[+]?[1-9][0-9]{9,14}") String contactPhone) {

    public SellerBusinessDetails {
        legalName = clean(legalName);
        displayName = clean(displayName);
        gstNumber = taxId(gstNumber);
        panNumber = taxId(panNumber);
        contactEmail = clean(contactEmail);
        contactPhone = clean(contactPhone);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String taxId(String value) {
        String normalized = clean(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }
}
