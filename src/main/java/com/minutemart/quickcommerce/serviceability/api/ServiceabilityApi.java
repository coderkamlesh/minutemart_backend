package com.minutemart.quickcommerce.serviceability.api;

import java.util.UUID;

/** Resolves a customer-owned address to the first ranked store currently accepting orders. */
public interface ServiceabilityApi {

    ServiceabilityDecision resolve(UUID customerId, UUID addressId);
}
