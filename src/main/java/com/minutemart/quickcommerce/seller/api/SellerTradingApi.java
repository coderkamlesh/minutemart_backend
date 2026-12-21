package com.minutemart.quickcommerce.seller.api;

import java.util.UUID;

public interface SellerTradingApi {
    /** Call within the purchase decision transaction to hold the seller lock until commit. */
    void requireEligible(UUID sellerId);
}
