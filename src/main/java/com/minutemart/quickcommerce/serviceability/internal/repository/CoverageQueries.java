package com.minutemart.quickcommerce.serviceability.internal.repository;

import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CoverageQueries {
    private final NamedParameterJdbcTemplate db;

    public record RankedStore(long revision, UUID storeId) {}

    public List<RankedStore> findRankedStores(String countryCode, String postalCode, CoverageStatus status) {
        // Keep the revision even when the scope has no active mappings.
        return db.query("""
                SELECT s.revision, c.store_id
                FROM serviceability.coverage_scope s
                LEFT JOIN serviceability.store_coverage c ON c.scope_id = s.id AND c.status = :status
                WHERE s.country_code = :country AND s.postal_code = :postal
                ORDER BY c.priority, c.store_id
                """, Map.of("country", countryCode, "postal", postalCode, "status", status.name()),
                new DataClassRowMapper<>(RankedStore.class));
    }
}
