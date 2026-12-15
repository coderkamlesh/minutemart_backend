package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.api.StockAvailability;
import com.minutemart.quickcommerce.inventory.internal.dto.FefoCandidate;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferLot;
import com.minutemart.quickcommerce.inventory.internal.entity.Stock;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockRepository extends JpaRepository<Stock, UUID> {
    @Modifying
    @Query(value = """
            INSERT INTO inventory.stock
                (id, stock_location_id, sku_id, batch_id, bin_id, on_hand_quantity, reserved_quantity,
                 blocked_quantity, version)
            VALUES (:id, :location, :sku, :batch, :bin, 0, 0, 0, 0)
            ON CONFLICT (stock_location_id, batch_id, bin_id) DO NOTHING
            """, nativeQuery = true)
    void ensureStock(@Param("id") UUID id, @Param("location") UUID location, @Param("sku") UUID sku,
            @Param("batch") UUID batch, @Param("bin") UUID bin);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Stock s where s.stockLocationId = :location
                and s.batchId = :batch and s.binId = :bin
            """)
    Stock lock(@Param("location") UUID location, @Param("batch") UUID batch, @Param("bin") UUID bin);

    @Query("""
            select new com.minutemart.quickcommerce.inventory.api.StockAvailability(
                s.skuId, sum(s.onHandQuantity - s.reservedQuantity - s.blockedQuantity))
            from Stock s, StockLocation l, InventoryBatch b
            where s.stockLocationId = l.id and s.batchId = b.id
                and l.locationType = :type and l.referenceId = :referenceId
                and s.skuId in :skuIds
                and (b.expiryDate is null or b.expiryDate >= :today)
                and s.onHandQuantity > s.reservedQuantity + s.blockedQuantity
            group by s.skuId
            """)
    List<StockAvailability> availability(@Param("type") StockLocationType type,
            @Param("referenceId") UUID referenceId, @Param("skuIds") Set<UUID> skuIds,
            @Param("today") LocalDate today);

    @Query("""
            select new com.minutemart.quickcommerce.inventory.internal.dto.FefoCandidate(
                s.id, s.batchId, s.binId, b.expiryDate, s.onHandQuantity - s.reservedQuantity - s.blockedQuantity)
            from Stock s, InventoryBatch b
            where s.stockLocationId = :locationId and s.skuId = :skuId and s.batchId = b.id
                and (b.expiryDate is null or b.expiryDate >= :today)
                and s.onHandQuantity > s.reservedQuantity + s.blockedQuantity
            order by case when b.expiryDate is null then 1 else 0 end, b.expiryDate, s.batchId, s.binId
            """)
    List<FefoCandidate> fefo(@Param("locationId") UUID locationId, @Param("skuId") UUID skuId,
            @Param("today") LocalDate today);

    @Query(value = """
            SELECT s.* FROM inventory.stock s
            JOIN inventory.inventory_batch b ON b.id = s.batch_id
            WHERE b.expiry_date < :today
              AND s.on_hand_quantity > s.reserved_quantity + s.blocked_quantity
            ORDER BY b.expiry_date, b.id, s.id
            LIMIT :batchSize
            FOR UPDATE OF s SKIP LOCKED
            """, nativeQuery = true)
    List<Stock> lockExpired(@Param("today") LocalDate today, @Param("batchSize") int batchSize);

    @Query("""
            select new com.minutemart.quickcommerce.inventory.internal.dto.TransferLot(
                s.id, b.id, s.binId, b.batchNumber, b.expiryDate, b.packVolumeM3)
            from Stock s, InventoryBatch b where s.batchId = b.id and s.id in :ids
            """)
    List<TransferLot> transferLots(@Param("ids") Set<UUID> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stock s where s.id = :id")
    Stock lockById(@Param("id") UUID id);
}
