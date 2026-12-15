package com.minutemart.quickcommerce.store.api;

import java.util.Set;
import java.util.UUID;

public interface StoreAssortmentApi {
    /** Listed candidates with active catalog and compatible active storage at an active store.
     * Does not check stock, price or opening hours. */
    Set<UUID> eligibleSkuIds(UUID storeId, Set<UUID> candidates);
}
