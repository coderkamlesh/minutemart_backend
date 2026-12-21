package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceiptItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GoodsReceiptItemRepository extends JpaRepository<GoodsReceiptItem, UUID> {
    @Query("""
            select i from GoodsReceiptItem i where i.rejectedQuantity > i.returnQuantity
            and i.goodsReceiptId in (select r.id from GoodsReceipt r where r.warehouseId = :warehouse)
            order by i.goodsReceiptId, i.lineNumber
            """)
    Page<GoodsReceiptItem> returnable(@Param("warehouse") UUID warehouseId, Pageable pageable);

    List<GoodsReceiptItem> findByGoodsReceiptIdOrderByLineNumberAsc(UUID receiptId);
}
