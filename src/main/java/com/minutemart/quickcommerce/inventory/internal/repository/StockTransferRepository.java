package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.enums.AllocationStatus;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockTransferRepository extends JpaRepository<StockTransfer, UUID> {
    Optional<StockTransfer> findByReplenishmentRequestId(UUID requestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from StockTransfer t where t.id = :id")
    Optional<StockTransfer> lock(@Param("id") UUID id);

    @Query("""
            select t from StockTransfer t where t.warehouseId = :warehouse
                and (:status is null or t.status = :status)
            order by t.createdAt desc, t.id
            """)
    Page<StockTransfer> outbound(@Param("warehouse") UUID warehouse, @Param("status") TransferStatus status,
            Pageable page);

    @Query("""
            select t from StockTransfer t where t.storeId = :store and t.dispatchedAt is not null
                and (:status is null or t.status = :status)
            order by t.dispatchedAt desc, t.id
            """)
    Page<StockTransfer> inbound(@Param("store") UUID store, @Param("status") TransferStatus status,
            Pageable page);

    @Query("""
            select distinct i.transferId from StockTransferAllocation a, StockTransferItem i, Stock s, InventoryBatch b
            where a.transferItemId = i.id and a.stockId = s.id and s.batchId = b.id
                and a.status = :reserved and b.expiryDate < :today order by i.transferId
            """)
    List<UUID> expiredReservations(@Param("reserved") AllocationStatus reserved, @Param("today") LocalDate today,
            Pageable page);
}
