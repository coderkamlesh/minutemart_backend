package com.minutemart.quickcommerce.cart.api;

import java.util.UUID;

/** Owner-scoped cart checkout evaluation and conditional completion. */
public interface CartApi {

    /** Fresh live quote for the customer's active cart. */
    CartCheckout evaluateCheckout(UUID customerId);

    /** Marks the active cart COMPLETED only when revision and fresh fingerprint match. */
    CartCheckout completeCheckout(UUID customerId, long expectedRevision, String expectedFingerprint);

    /** After stock confirmation, complete only the purchased cart. A changed or absent cart is a safe no-op. */
    void completePurchasedCart(UUID customerId, UUID cartId, long revision);
}
