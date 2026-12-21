package com.minutemart.quickcommerce.store.internal.repository;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StoreCapacityQueries {
    private final NamedParameterJdbcTemplate db;

    public Optional<BigDecimal> allocatedCapacity(UUID storeId) {
        return Optional.ofNullable(db.queryForObject("""
                SELECT sum(b.capacity_m3)
                FROM store.store_bin b JOIN store.store_zone z ON z.id = b.zone_id
                WHERE z.store_id = :storeId
                """, Map.of("storeId", storeId), BigDecimal.class));
    }
}
