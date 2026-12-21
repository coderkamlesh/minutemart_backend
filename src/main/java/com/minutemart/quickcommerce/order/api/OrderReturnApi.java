package com.minutemart.quickcommerce.order.api;

import java.util.UUID;

/** Fulfillment reports a received and inspected store return. */
public interface OrderReturnApi {
    /** Idempotent per order: moves a confirmed order to RETURNED and wakes refund reconciliation. */
    void recordReturn(UUID orderId, UUID packageId);
}
