package com.minutemart.quickcommerce.payment.api;

import java.util.UUID;

/** The order module supplies the authenticated owner's server-side checkout terms. */
public interface PaymentInitiationApi {
    record Started(PaymentApi.Attempt attempt, String provider, String providerReference) {}

    Started initiate(UUID orderId, PaymentApi.PaymentTerms terms, String operationKey);
}
