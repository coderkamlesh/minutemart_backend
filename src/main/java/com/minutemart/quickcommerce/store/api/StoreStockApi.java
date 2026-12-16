package com.minutemart.quickcommerce.store.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface StoreStockApi {
    record Bin(UUID id, String storageType, BigDecimal remainingM3) {}

    void lockSite(UUID store);
    void requireKeeper(UUID store, UUID actor, Set<String> roles);
    void requireManager(UUID store, UUID actor, Set<String> roles);
    void requireRead(UUID store, UUID actor, Set<String> roles);
    List<Bin> bins(UUID store, String storageType);
    void adjust(UUID store, UUID bin, String storageType, BigDecimal delta, UUID actor);
    Map<UUID, BigDecimal> occupancy(UUID store);
}
