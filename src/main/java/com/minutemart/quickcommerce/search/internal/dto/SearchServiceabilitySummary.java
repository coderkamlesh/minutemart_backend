package com.minutemart.quickcommerce.search.internal.dto;

import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SearchServiceabilitySummary(
        ServiceabilityOutcome outcome,
        UUID storeId,
        String postalCode,
        Long coverageRevision) {
}
