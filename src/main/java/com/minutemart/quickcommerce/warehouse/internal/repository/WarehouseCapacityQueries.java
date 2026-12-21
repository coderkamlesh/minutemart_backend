package com.minutemart.quickcommerce.warehouse.internal.repository;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class WarehouseCapacityQueries {
    private final NamedParameterJdbcTemplate db;

    public Optional<BigDecimal> allocatedCapacity(UUID warehouseId) {
        return Optional.ofNullable(db.queryForObject("""
                SELECT sum(b.capacity_m3)
                FROM warehouse.warehouse_bin b JOIN warehouse.warehouse_zone z ON z.id = b.zone_id
                WHERE z.warehouse_id = :warehouseId
                """, Map.of("warehouseId", warehouseId), BigDecimal.class));
    }
}
