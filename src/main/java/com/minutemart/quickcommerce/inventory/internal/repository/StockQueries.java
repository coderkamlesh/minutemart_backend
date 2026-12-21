package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.api.StockAvailability;
import com.minutemart.quickcommerce.inventory.internal.dto.FefoCandidate;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferLot;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StockQueries {
    private final NamedParameterJdbcTemplate db;

    public List<StockAvailability> availability(StockLocationType type, UUID referenceId, Set<UUID> skuIds,
            LocalDate today) {
        if (skuIds.isEmpty()) {
            return List.of();
        }
        return db.query("""
                SELECT s.sku_id, sum(s.on_hand_quantity - s.reserved_quantity - s.blocked_quantity) available_quantity
                FROM inventory.stock s
                JOIN inventory.stock_location l ON l.id = s.stock_location_id
                JOIN inventory.inventory_batch b ON b.id = s.batch_id
                WHERE l.location_type = :type AND l.reference_id = :referenceId AND s.sku_id IN (:skuIds)
                  AND (b.expiry_date IS NULL OR b.expiry_date >= :today)
                  AND s.on_hand_quantity > s.reserved_quantity + s.blocked_quantity
                GROUP BY s.sku_id
                """, Map.of("type", type.name(), "referenceId", referenceId, "skuIds", skuIds, "today", today),
                new DataClassRowMapper<>(StockAvailability.class));
    }

    public List<FefoCandidate> fefo(UUID locationId, UUID skuId, LocalDate today) {
        return db.query("""
                SELECT s.id stock_id, s.batch_id, s.bin_id, b.expiry_date,
                       s.on_hand_quantity - s.reserved_quantity - s.blocked_quantity available_quantity
                FROM inventory.stock s JOIN inventory.inventory_batch b ON b.id = s.batch_id
                WHERE s.stock_location_id = :locationId AND s.sku_id = :skuId
                  AND (b.expiry_date IS NULL OR b.expiry_date >= :today)
                  AND s.on_hand_quantity > s.reserved_quantity + s.blocked_quantity
                ORDER BY b.expiry_date NULLS LAST, s.batch_id, s.bin_id
                """, Map.of("locationId", locationId, "skuId", skuId, "today", today),
                new DataClassRowMapper<>(FefoCandidate.class));
    }

    public List<TransferLot> transferLots(Set<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return db.query("""
                SELECT s.id stock_id, s.batch_id, s.bin_id, b.batch_number, b.expiry_date, b.pack_volume_m3
                FROM inventory.stock s JOIN inventory.inventory_batch b ON b.id = s.batch_id
                WHERE s.id IN (:ids)
                """, Map.of("ids", ids), new DataClassRowMapper<>(TransferLot.class));
    }
}
