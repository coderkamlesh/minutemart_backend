package com.minutemart.quickcommerce.store.api;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface StoreDemandApi {
    record Level(UUID skuId, long reorderLevel, long maximumStockLevel) {}
    record Demand(UUID requestId, UUID itemId, UUID skuId, Long approvedQuantity) {}
    record Supply(UUID warehouseId, List<Level> levels, List<Demand> demand) {}
    record DraftLine(UUID skuId, long quantity) {}

    List<UUID> storesAfter(UUID cursor);
    UUID lockSource(UUID store);
    Supply supply(UUID store, int offset);
    List<Demand> settledApprovals(UUID store);
    void replay(UUID store, UUID request);
    Optional<UUID> existing(UUID store, String key);
    UUID draft(UUID store, UUID actor, Set<String> roles, String key, List<DraftLine> lines);
}
