package com.minutemart.quickcommerce.seller.api;

public interface SellerProcurementApi {
    /**
     * Call from the purchase creation transaction so the seller lock covers the decision.
     * Persist the returned terms with the order; this operation does not create or reserve stock.
     */
    ProcurementSnapshot preparePurchase(PreparePurchaseCommand command);
}
