package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID> {
    Optional<PurchaseOrder> findByWarehouseIdAndIdempotencyKey(UUID warehouseId, String key);

    Optional<PurchaseOrder> findByIdAndWarehouseId(UUID id, UUID warehouseId);

    @Query("""
            select p from PurchaseOrder p where p.warehouseId = :warehouse
            and p.status in (:issued, :partial)
            and exists (select i.id from PurchaseOrderItem i where i.purchaseOrderId = p.id
                and i.receivedQuantity - i.rejectedQuantity < i.orderedQuantity - i.creditedQuantity)
            order by p.expectedDeliveryAt, p.id
            """)
    Page<PurchaseOrder> pendingReceipt(@Param("warehouse") UUID warehouseId,
            @Param("issued") PurchaseOrderStatus issued, @Param("partial") PurchaseOrderStatus partial,
            Pageable pageable);

    @Query("""
            select p from PurchaseOrder p where p.warehouseId = :warehouse
            and (:status is null or p.status = :status)
            and (:seller is null or p.sellerId = :seller)
            order by p.orderedAt desc, p.id
            """)
    Page<PurchaseOrder> list(@Param("warehouse") UUID warehouseId, @Param("status") PurchaseOrderStatus status,
            @Param("seller") UUID sellerId, Pageable pageable);
}
