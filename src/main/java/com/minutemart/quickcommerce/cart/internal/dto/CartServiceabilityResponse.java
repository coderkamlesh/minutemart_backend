package com.minutemart.quickcommerce.cart.internal.dto;

import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import java.util.UUID;

public record CartServiceabilityResponse(
        ServiceabilityOutcome outcome,
        UUID storeId,
        Long coverageRevision) {
}
