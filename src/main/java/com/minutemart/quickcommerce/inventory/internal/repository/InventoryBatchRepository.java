package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.InventoryBatch;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryBatchRepository extends JpaRepository<InventoryBatch, UUID> {
    @Modifying
    @Query(value = """
            INSERT INTO inventory.inventory_batch
                (id, sku_id, seller_id, batch_number, manufacture_date, expiry_date, unit_cost,
                 currency, pack_volume_m3, status)
            VALUES (:id, :sku, :seller, :batch, :made, :expiry, :cost, :currency, :volume, 'ACTIVE')
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    void ensureBatch(@Param("id") UUID id, @Param("sku") UUID sku, @Param("seller") UUID seller,
            @Param("batch") String batch, @Param("made") LocalDate made, @Param("expiry") LocalDate expiry,
            @Param("cost") BigDecimal cost, @Param("currency") String currency, @Param("volume") BigDecimal volume);

    @Query(value = """
            SELECT id FROM inventory.inventory_batch
            WHERE sku_id = :sku AND seller_id = :seller AND batch_number = :batch
              AND manufacture_date IS NOT DISTINCT FROM :made AND expiry_date IS NOT DISTINCT FROM :expiry
              AND unit_cost = :cost AND currency = :currency AND pack_volume_m3 = :volume
            """, nativeQuery = true)
    UUID batchId(@Param("sku") UUID sku, @Param("seller") UUID seller, @Param("batch") String batch,
            @Param("made") LocalDate made, @Param("expiry") LocalDate expiry, @Param("cost") BigDecimal cost,
            @Param("currency") String currency, @Param("volume") BigDecimal volume);
}
