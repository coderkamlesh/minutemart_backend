package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.api.WarehouseStockApi;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.repository.PutawayItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseBinRepository;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseStockService implements WarehouseStockApi {
    private final WarehouseStaffAccess access;
    private final StorageLocations locations;
    private final WarehouseBinRepository bins;
    private final JdbcClient db;

    private final PutawayItemRepository items;
    private final ApplicationEventPublisher events;

    public List<UUID> sitesAfter(UUID cursor) {
        return db.sql("SELECT id FROM warehouse.warehouse WHERE CAST(? AS uuid) IS NULL OR id>? ORDER BY id LIMIT 100")
                .params(cursor, cursor).query(UUID.class).list();
    }

    public List<Placement> placements(UUID site) {
        locations.lock(site);
        return db.sql("""
                SELECT i.id,i.putaway_id,i.bin_id,i.quantity,i.pack_volume_m3,
                       p.completed_at>CURRENT_TIMESTAMP-interval '5 minutes' recent
                FROM warehouse.putaway p JOIN warehouse.putaway_item i ON i.putaway_id=p.id
                WHERE p.warehouse_id=? AND p.status='COMPLETED'
                """).param(site).query(Placement.class).list();
    }

    public List<Capacity> releases(UUID site) {
        return db.sql("""
                SELECT b.id,b.released_volume_m3 FROM warehouse.warehouse_bin b
                JOIN warehouse.warehouse_zone z ON z.id=b.zone_id WHERE z.warehouse_id=?
                """).param(site).query(Capacity.class).list();
    }

    public void replay(UUID site, UUID putaway) {
        var facts = items.handoverEvents(putaway);
        if (facts.isEmpty() || facts.size() != items.itemCount(putaway)
                || facts.stream().anyMatch(event -> !event.warehouseId().equals(site))) {
            throw new IllegalStateException("Incomplete warehouse handover");
        }
        facts.forEach(events::publishEvent);
    }

    public void requireKeeper(UUID site, UUID actor, Set<String> roles) {
        access.requireStoreKeeper(site, new ReceivingActor(actor, roles));
    }

    public void requireManager(UUID site, UUID actor, Set<String> roles) {
        access.requireManager(site, new ReceivingActor(actor, roles));
    }

    public void requireRead(UUID site, UUID actor, Set<String> roles) {
        access.requireStockRead(site, new ReceivingActor(actor, roles));
    }

    public void adjust(UUID site, UUID id, BigDecimal delta, UUID actor) {
        StorageLocations.requireActive(locations.lock(site).getStatus());
        var bin = bins.findById(id).orElseThrow();
        var zone = locations.zone(site, bin.getZoneId());
        if (delta.signum() > 0) {
            StorageLocations.requireActive(zone.getStatus());
            StorageLocations.requireActive(bin.getStatus());
        }
        bin.adjustVolume(delta, actor);
    }

    public Map<UUID, BigDecimal> occupancy(UUID site) {
        var totals = new HashMap<UUID, BigDecimal>();
        db.sql("""
                SELECT b.id,b.occupied_volume_m3 FROM warehouse.warehouse_bin b
                JOIN warehouse.warehouse_zone z ON z.id=b.zone_id WHERE z.warehouse_id=?
                """).param(site).query((rs, row) -> Map.entry(rs.getObject(1, UUID.class), rs.getBigDecimal(2)))
                .list().forEach(row -> totals.put(row.getKey(), row.getValue()));
        return Map.copyOf(totals);
    }
}
