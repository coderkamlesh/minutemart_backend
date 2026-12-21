package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferReceipt;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferReceiptRepository extends JpaRepository<TransferReceipt, UUID> {
    Optional<TransferReceipt> findByDispatchIdAndIdempotencyKey(UUID dispatchId, String key);

    @Query("""
            select r from TransferReceipt r, TransferDispatch d
            where r.dispatchId = d.id and d.transferId = :id order by r.receivedAt, r.id
            """)
    List<TransferReceipt> forTransfer(@Param("id") UUID id);
}
