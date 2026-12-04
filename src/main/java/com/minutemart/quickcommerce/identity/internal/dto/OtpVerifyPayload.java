package com.minutemart.quickcommerce.identity.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record OtpVerifyPayload(
        @NotNull(message = "Challenge ID is required.")
        UUID challengeId,
        @NotBlank(message = "OTP is required.")
        @Pattern(regexp = "\\d{6}", message = "OTP must be 6 digits.")
        String otp,
        @Size(max = 255, message = "Device ID must be at most 255 characters.")
        String deviceId) {
}
