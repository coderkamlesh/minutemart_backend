package com.minutemart.quickcommerce.customer.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Builder;

@Builder
public record CompleteRegistrationRequest(
        @NotBlank(message = "Registration token is required.")
        String registrationToken,
        @NotBlank(message = "First name is required.")
        @Size(max = 100, message = "First name must be at most 100 characters.")
        String firstName,
        @Size(max = 100, message = "Last name must be at most 100 characters.")
        String lastName,
        @NotNull(message = "Date of birth is required.")
        @PastOrPresent(message = "Date of birth cannot be in the future.")
        LocalDate dateOfBirth,
        @Size(max = 255, message = "Device ID must be at most 255 characters.")
        String deviceId) {
}
