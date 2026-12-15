package com.minutemart.quickcommerce.store.api;

import java.util.UUID;

public interface StoreOperationsApi {
    /** Current local order eligibility, excluding delivery coverage, capacity and stock. */
    boolean canAcceptOrders(UUID storeId);
}
