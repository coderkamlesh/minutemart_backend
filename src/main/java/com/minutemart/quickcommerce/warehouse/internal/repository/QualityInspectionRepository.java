package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.QualityInspection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QualityInspectionRepository extends JpaRepository<QualityInspection, UUID> {
    @Query("""
            select q from QualityInspection q where q.goodsReceiptItemId in
                (select i.id from GoodsReceiptItem i where i.goodsReceiptId = :receipt)
            order by q.inspectedAt desc, q.id
            """)
    List<QualityInspection> history(@Param("receipt") UUID receiptId);

    @Query("""
            select q from QualityInspection q where q.id = :id and exists
                (select i.id from GoodsReceiptItem i, GoodsReceipt r
                 where i.id = q.goodsReceiptItemId and r.id = i.goodsReceiptId and r.warehouseId = :warehouse)
            """)
    Optional<QualityInspection> findInWarehouse(@Param("warehouse") UUID warehouseId, @Param("id") UUID id);
}
