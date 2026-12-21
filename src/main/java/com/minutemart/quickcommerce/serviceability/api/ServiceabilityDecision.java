package com.minutemart.quickcommerce.serviceability.api;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ServiceabilityDecision(
        ServiceabilityOutcome outcome,
        UUID addressId,
        String countryCode,
        String postalCode,
        UUID storeId,
        Long coverageRevision,
        Instant decisionTime) {
}
