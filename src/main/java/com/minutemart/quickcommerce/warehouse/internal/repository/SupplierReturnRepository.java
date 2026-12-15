package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturn;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierReturnRepository extends JpaRepository<SupplierReturn, UUID> {
    Optional<SupplierReturn> findByWarehouseIdAndIdempotencyKey(UUID warehouseId, String key);

    Optional<SupplierReturn> findByIdAndWarehouseId(UUID id, UUID warehouseId);

    @Query("""
            select r from SupplierReturn r where r.warehouseId = :warehouse
            and (:status is null or r.status = :status)
            and (:receipt is null or r.goodsReceiptId = :receipt)
            order by r.createdAt desc, r.id
            """)
    Page<SupplierReturn> list(@Param("warehouse") UUID warehouseId, @Param("status") SupplierReturnStatus status,
            @Param("receipt") UUID receiptId, Pageable pageable);
}
