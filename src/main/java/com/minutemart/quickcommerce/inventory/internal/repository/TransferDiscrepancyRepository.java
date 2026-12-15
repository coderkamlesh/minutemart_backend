package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferDiscrepancy;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferDiscrepancyRepository extends JpaRepository<TransferDiscrepancy, UUID> {
    @Query("""
            select c from TransferDiscrepancy c, TransferReceiptItem i, TransferReceipt r, TransferDispatch d
            where c.receiptItemId = i.id and i.receiptId = r.id and r.dispatchId = d.id and d.transferId = :id
            order by r.receivedAt, c.id
            """)
    List<TransferDiscrepancy> forTransfer(@Param("id") UUID id);
}
