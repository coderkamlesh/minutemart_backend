package com.minutemart.quickcommerce.identity.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpRequestPayload(
        @NotBlank(message = "Mobile number is required.")
        @Pattern(regexp = "^[6-9]\\d{9}$", message = "Mobile number must be a valid 10-digit Indian mobile number.")
        String mobileNumber) {
}
