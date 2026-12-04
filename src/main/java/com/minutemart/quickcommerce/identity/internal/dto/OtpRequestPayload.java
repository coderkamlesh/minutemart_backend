package com.minutemart.quickcommerce.identity.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OtpRequestPayload(
        @NotBlank(message = "Mobile number is required.")
        @Size(max = 20, message = "Mobile number is too long.")
        String mobileNumber) {
}
