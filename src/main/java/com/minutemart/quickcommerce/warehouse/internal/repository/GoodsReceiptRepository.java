package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceipt;
import com.minutemart.quickcommerce.warehouse.internal.enums.GoodsReceiptStatus;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, UUID> {
    Optional<GoodsReceipt> findByWarehouseIdAndIdempotencyKey(UUID warehouseId, String key);

    Optional<GoodsReceipt> findByIdAndWarehouseId(UUID id, UUID warehouseId);

    @Query("""
            select r from GoodsReceipt r where r.warehouseId = :warehouse
            and exists (select i.id from GoodsReceiptItem i where i.goodsReceiptId = r.id
                and i.acceptedQuantity > i.allocatedQuantity and (i.expiryDate is null or i.expiryDate >= :today))
            order by r.receivedAt, r.id
            """)
    Page<GoodsReceipt> pendingPutaway(@Param("warehouse") UUID warehouseId, @Param("today") LocalDate today,
            Pageable pageable);

    @Query("""
            select r from GoodsReceipt r where r.warehouseId = :warehouse
            and r.status in (:pending, :partial)
            order by r.receivedAt, r.id
            """)
    Page<GoodsReceipt> pendingInspection(@Param("warehouse") UUID warehouseId,
            @Param("pending") GoodsReceiptStatus pending, @Param("partial") GoodsReceiptStatus partial,
            Pageable pageable);

    @Query("""
            select r from GoodsReceipt r where r.warehouseId = :warehouse
            and (:status is null or r.status = :status)
            and (:orderId is null or r.purchaseOrderId = :orderId)
            order by r.receivedAt desc, r.id
            """)
    Page<GoodsReceipt> list(@Param("warehouse") UUID warehouseId, @Param("status") GoodsReceiptStatus status,
            @Param("orderId") UUID orderId, Pageable pageable);
}
