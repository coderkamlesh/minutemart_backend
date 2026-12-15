package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StoreStorageQueries {
    private final NamedParameterJdbcTemplate db;

    public List<StorageType> usableTypes(UUID storeId, DarkStoreStatus active) {
        return db.query("""
                SELECT DISTINCT z.storage_type FROM store.store_zone z
                JOIN store.dark_store s ON s.id = z.store_id
                WHERE z.store_id = :storeId AND z.status = :active AND s.status = :active
                  AND EXISTS (SELECT 1 FROM store.store_bin b WHERE b.zone_id = z.id AND b.status = :active)
                """, Map.of("storeId", storeId, "active", active.name()),
                (rs, row) -> StorageType.valueOf(rs.getString("storage_type")));
    }
}
