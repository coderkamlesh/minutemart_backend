package com.minutemart.quickcommerce.customer.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record UpdateProfileRequest(
        @NotBlank(message = "First name is required.")
        @Size(max = 100, message = "First name must not exceed 100 characters.")
        String firstName,

        @Size(max = 100, message = "Last name must not exceed 100 characters.")
        String lastName,

        @NotNull(message = "Date of birth is required.")
        @PastOrPresent(message = "Date of birth cannot be in the future.")
        LocalDate dateOfBirth,

        @Size(max = 512, message = "Profile image URL must not exceed 512 characters.")
        @Pattern(regexp = "^(?:https?://\\S+|/api/v1/customer/profile/_managed-media/\\S+)$", message = "Profile image URL must be an HTTP URL or the current managed image URL.")
        String profileImageUrl) {
}
