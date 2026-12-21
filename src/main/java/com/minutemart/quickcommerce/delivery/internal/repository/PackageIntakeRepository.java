package com.minutemart.quickcommerce.delivery.internal.repository;

import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi.ReadyPackage;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PackageIntakeRepository {
    private final NamedParameterJdbcTemplate db;

    public void insertOnce(ReadyPackage item) {
        var params = Map.of("packageId", item.packageId(), "orderId", item.orderId(),
                "storeId", item.storeId(), "totalPacks", item.totalPacks());
        int inserted = db.update("""
                INSERT INTO delivery.package_intake (package_id, order_id, store_id, total_packs)
                VALUES (:packageId, :orderId, :storeId, :totalPacks)
                ON CONFLICT DO NOTHING
                """, params);
        if (inserted == 1) {
            return;
        }

        // Either unique index can win the race. Check the committed receipt in a new statement.
        Boolean replay = db.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM delivery.package_intake
                    WHERE package_id = :packageId AND order_id = :orderId
                      AND store_id = :storeId AND total_packs = :totalPacks
                )
                """, params, Boolean.class);
        if (!Boolean.TRUE.equals(replay)) {
            throw new IllegalStateException("Conflicting package intake for order " + item.orderId());
        }
    }
}
