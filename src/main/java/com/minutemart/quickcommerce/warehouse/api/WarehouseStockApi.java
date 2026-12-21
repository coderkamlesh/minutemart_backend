package com.minutemart.quickcommerce.warehouse.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface WarehouseStockApi {
    record Placement(UUID id, UUID putawayId, UUID binId, long quantity, BigDecimal packVolumeM3, boolean recent) {}
    record Capacity(UUID id, BigDecimal releasedVolumeM3) {}

    List<UUID> sitesAfter(UUID cursor);
    List<Placement> placements(UUID site);
    List<Capacity> releases(UUID site);
    void replay(UUID site, UUID putaway);

    void requireKeeper(UUID site, UUID actor, Set<String> roles);
    void requireRead(UUID site, UUID actor, Set<String> roles);
    void requireManager(UUID site, UUID actor, Set<String> roles);
    void adjust(UUID site, UUID bin, BigDecimal delta, UUID actor);
    Map<UUID, BigDecimal> occupancy(UUID site);
}
