package com.minutemart.quickcommerce.payment.api;

import java.util.UUID;

/** Development and test controls. Never expose these operations through a live provider. */
public interface MockPaymentApi {
    enum Scenario {
        PENDING, SUCCESS, FAILURE, TIMEOUT, LOOKUP, DUPLICATE_CALLBACK, LATE_SUCCESS, REFUND_SUCCESS, REFUND_FAILURE
    }

    record Simulation(Scenario scenario, PaymentApi.Attempt attempt, String refundStatus) {}

    Simulation simulate(UUID orderId, UUID attemptId, Scenario scenario, UUID refundId);
}
