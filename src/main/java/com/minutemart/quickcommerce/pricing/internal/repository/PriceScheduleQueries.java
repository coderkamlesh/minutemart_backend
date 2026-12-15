package com.minutemart.quickcommerce.pricing.internal.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PriceScheduleQueries {
    private final NamedParameterJdbcTemplate db;

    /** Called under the price scope lock. An absent upper bound means an open-ended schedule. */
    public record ScheduleState(long lastRevision, long overlapCount) {}

    public ScheduleState inspect(UUID storeId, UUID skuId, Instant start, Instant end) {
        return db.queryForObject("""
                SELECT coalesce(max(revision), 0) last_revision,
                       count(*) FILTER (WHERE (effective_until IS NULL OR effective_until > :start)
                           AND (CAST(:end AS timestamptz) IS NULL OR effective_from < :end)) overlap_count
                FROM pricing.sku_price WHERE store_id = :storeId AND sku_id = :skuId
                """, new MapSqlParameterSource("storeId", storeId).addValue("skuId", skuId)
                        .addValue("start", Timestamp.from(start))
                        .addValue("end", end == null ? null : Timestamp.from(end)),
                new DataClassRowMapper<>(ScheduleState.class));
    }
}
