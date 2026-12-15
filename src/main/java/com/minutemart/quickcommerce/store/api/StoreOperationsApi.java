package com.minutemart.quickcommerce.store.api;

import java.util.Set;
import java.util.UUID;

public interface StoreOperationsApi {
    /** Current local order eligibility, excluding delivery coverage, capacity and stock. */
    boolean canAcceptOrders(UUID storeId);

    /** Subset currently accepting orders. Ranking belongs to the caller. */
    Set<UUID> acceptingStoreIds(Set<UUID> storeIds);

    /** Whether the store record exists, regardless of its current status. */
    boolean exists(UUID storeId);
}
