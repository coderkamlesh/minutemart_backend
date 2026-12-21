package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatchItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferDispatchItemRepository extends JpaRepository<TransferDispatchItem, UUID> {
    @Query("""
            select i from TransferDispatchItem i, TransferDispatch d
            where i.dispatchId = d.id and d.transferId = :id order by d.dispatchedAt, i.id
            """)
    List<TransferDispatchItem> forTransfer(@Param("id") UUID id);
}
