package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferReceiptItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferReceiptItemRepository extends JpaRepository<TransferReceiptItem, UUID> {
    @Query("""
            select i from TransferReceiptItem i, TransferReceipt r, TransferDispatch d
            where i.receiptId = r.id and r.dispatchId = d.id and d.transferId = :id order by r.receivedAt, i.id
            """)
    List<TransferReceiptItem> forTransfer(@Param("id") UUID id);
}
