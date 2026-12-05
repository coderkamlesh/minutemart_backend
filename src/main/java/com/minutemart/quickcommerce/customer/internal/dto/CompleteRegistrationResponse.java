package com.minutemart.quickcommerce.customer.internal.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;

@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CompleteRegistrationResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UUID accountId,
        UUID customerId,
        String firstName,
        String lastName,
        LocalDate dateOfBirth) {
}
