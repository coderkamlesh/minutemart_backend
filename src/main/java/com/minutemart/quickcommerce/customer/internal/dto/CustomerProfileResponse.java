package com.minutemart.quickcommerce.customer.internal.dto;

import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CustomerProfileResponse(
        UUID customerId,
        UUID accountId,
        String firstName,
        String lastName,
        String profileImageUrl,
        LocalDate dateOfBirth,
        CustomerStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static CustomerProfileResponse from(Customer customer) {
        return CustomerProfileResponse.builder()
                .customerId(customer.getId())
                .accountId(customer.getAccountId())
                .firstName(customer.getFirstName())
                .lastName(customer.getLastName())
                .profileImageUrl(customer.getProfileImageUrl())
                .dateOfBirth(customer.getDateOfBirth())
                .status(customer.getStatus())
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }
}
