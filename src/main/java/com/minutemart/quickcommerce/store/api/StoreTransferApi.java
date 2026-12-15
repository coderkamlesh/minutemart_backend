package com.minutemart.quickcommerce.store.api;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface StoreTransferApi {
    /** Lock the destination and return current eligible SKU storage types. */
    Map<UUID, String> eligibleStorage(UUID storeId, Set<UUID> skuIds);

    void requireReceivingRead(UUID storeId, UUID accountId, Set<String> roles);

    void requireReceiver(UUID storeId, UUID accountId, Set<String> roles);

    void requireManager(UUID storeId, UUID accountId, Set<String> roles);
}
