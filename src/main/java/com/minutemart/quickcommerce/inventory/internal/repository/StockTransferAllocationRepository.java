package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferAllocation;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockTransferAllocationRepository extends JpaRepository<StockTransferAllocation, UUID> {
    @Query("""
            select a from StockTransferAllocation a, StockTransferItem i
            where a.transferItemId = i.id and i.transferId = :id order by a.allocatedAt, a.id
            """)
    List<StockTransferAllocation> forTransfer(@Param("id") UUID id);
}
