package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import jakarta.persistence.LockModeType;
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
}
