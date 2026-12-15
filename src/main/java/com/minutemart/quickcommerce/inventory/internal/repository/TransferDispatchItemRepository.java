package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.dto.DispatchVolume;
import com.minutemart.quickcommerce.inventory.internal.dto.TransitLine;
import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatchItem;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferDispatchItemRepository extends JpaRepository<TransferDispatchItem, UUID> {
    @Query("""
            select i from TransferDispatchItem i, TransferDispatch d
            where i.dispatchId = d.id and d.transferId = :id order by d.dispatchedAt, i.id
            """)
    List<TransferDispatchItem> forTransfer(@Param("id") UUID id);

    @Query("""
            select new com.minutemart.quickcommerce.inventory.internal.dto.DispatchVolume(i.binId, sum(i.volumeM3))
            from TransferDispatchItem i where i.binId in :binIds group by i.binId
            """)
    List<DispatchVolume> dispatchedVolumes(@Param("binIds") Set<UUID> binIds);

    @Query("""
            select new com.minutemart.quickcommerce.inventory.internal.dto.TransitLine(
                t.id, d.id, line.id, s.skuId, s.batchId, line.quantity,
                line.quantity - line.receivedQuantity - line.shortageQuantity, d.dispatchedAt)
            from TransferDispatchItem line, TransferDispatch d, StockTransfer t, StockTransferAllocation a, Stock s
            where line.dispatchId = d.id and d.transferId = t.id and a.id = line.allocationId and s.id = a.stockId
                and line.receivedQuantity < line.quantity - line.shortageQuantity
                and ((:source = true and t.warehouseId = :site) or (:source = false and t.storeId = :site))
            order by d.dispatchedAt, line.id
            """)
    Page<TransitLine> transit(@Param("source") boolean source, @Param("site") UUID site, Pageable page);
}
