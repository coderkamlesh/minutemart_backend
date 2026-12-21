package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.api.StoreStockApi;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.StoreBinRepository;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreStockService implements StoreStockApi {
    private final StoreStaffAccess access;
    private final StoreLocations locations;
    private final StoreBinRepository bins;
    private final NamedParameterJdbcTemplate db;

    public void lockSite(UUID store) {
        locations.lock(store);
    }

    public void requireKeeper(UUID store, UUID actor, Set<String> roles) {
        access.requireAssignment(store, actor, roles, StaffDesignation.STORE_KEEPER);
    }

    public void requireManager(UUID store, UUID actor, Set<String> roles) {
        access.requireAssignment(store, actor, roles, StaffDesignation.MANAGER);
    }

    public void requireRead(UUID store, UUID actor, Set<String> roles) {
        access.requireRead(store, actor, roles, StaffDesignation.STORE_KEEPER);
    }

    public List<Bin> bins(UUID store, String storageType) {
        return db.query("""
                SELECT b.id, z.storage_type, b.capacity_m3 - b.occupied_volume_m3 AS remaining_m3
                FROM store.store_bin b JOIN store.store_zone z ON b.zone_id=z.id
                WHERE z.store_id=:store AND z.storage_type=:storageType AND z.status='ACTIVE' AND b.status='ACTIVE'
                ORDER BY b.id
                """,
                new MapSqlParameterSource("store", store)
                        .addValue("storageType", storageType),
                new DataClassRowMapper<>(Bin.class));
    }

    public void adjust(UUID store, UUID id, String storageType, BigDecimal delta, UUID actor) {
        StoreLocations.requireActive(locations.lock(store).getStatus());
        var bin = bins.findById(id).orElseThrow(StoreStockService::invalid);
        var zone = locations.zone(store, bin.getZoneId());
        StoreLocations.requireActive(zone.getStatus());
        StoreLocations.requireActive(bin.getStatus());
        if (storageType != null && !zone.getStorageType().name().equals(storageType)) {
            throw invalid();
        }
        bin.adjustVolume(delta, actor);
    }

    private static DarkStoreException invalid() {
        return new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.ASSORTMENT_STORAGE_UNAVAILABLE);
    }

    public Map<UUID, BigDecimal> occupancy(UUID store) {
        var totals = new HashMap<UUID, BigDecimal>();
        db.query("""
                SELECT b.id, b.occupied_volume_m3 FROM store.store_bin b
                JOIN store.store_zone z ON z.id=b.zone_id WHERE z.store_id=:store
                """,
                new MapSqlParameterSource("store", store),
                (rs, row) -> Map.entry(rs.getObject(1, UUID.class), rs.getBigDecimal(2))).forEach(row -> totals.put(row.getKey(), row.getValue()));
        return Map.copyOf(totals);
    }
}
