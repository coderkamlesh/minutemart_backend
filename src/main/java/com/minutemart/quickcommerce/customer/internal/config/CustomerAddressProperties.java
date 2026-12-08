package com.minutemart.quickcommerce.customer.internal.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("customer.address")
public record CustomerAddressProperties(
        @Min(1) @Max(50) int maxPerCustomer) {
}
