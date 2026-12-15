package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.events.GoodsPutAwayEvent;
import com.minutemart.quickcommerce.warehouse.internal.entity.PutawayItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PutawayItemRepository extends JpaRepository<PutawayItem, UUID> {
    @Query("select count(i) from PutawayItem i where i.putawayId = :id")
    long itemCount(@Param("id") UUID id);

    @Query("""
            select new com.minutemart.quickcommerce.warehouse.events.GoodsPutAwayEvent(
                i.id, p.warehouseId, i.binId, b.skuId, po.sellerId,
                b.batchNumber, b.manufacturedAt, b.expiryDate,
                l.unitCost, po.currency, i.packVolumeM3, i.quantity, p.completedBy, p.completedAt)
            from PutawayItem i, Putaway p, GoodsReceipt r, GoodsReceiptItem b, PurchaseOrder po, PurchaseOrderItem l
            where i.putawayId = :id and p.id = i.putawayId
                and r.id = p.goodsReceiptId and r.warehouseId = p.warehouseId
                and b.id = i.goodsReceiptItemId and b.goodsReceiptId = r.id
                and po.id = r.purchaseOrderId and po.warehouseId = p.warehouseId
                and l.id = b.purchaseOrderItemId and l.purchaseOrderId = po.id and l.skuId = b.skuId
            order by i.lineNumber
            """)
    List<GoodsPutAwayEvent> handoverEvents(@Param("id") UUID id);

    List<PutawayItem> findByPutawayIdOrderByLineNumberAsc(UUID putawayId);
}
