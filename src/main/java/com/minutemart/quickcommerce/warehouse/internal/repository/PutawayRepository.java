package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.Putaway;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PutawayRepository extends JpaRepository<Putaway, UUID> {
    Optional<Putaway> findByWarehouseIdAndIdempotencyKey(UUID warehouseId, String key);

    Optional<Putaway> findByIdAndWarehouseId(UUID id, UUID warehouseId);

    @Query("""
            select p.id from Putaway p where p.handoverPublishedAt is null
            order by p.completedAt, p.id
            """)
    List<UUID> unpublished(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Putaway p where p.id = :id and p.handoverPublishedAt is null")
    Optional<Putaway> lockUnpublished(@Param("id") UUID id);

    @Query("""
            select p from Putaway p where p.warehouseId = :warehouse
            and (:receipt is null or p.goodsReceiptId = :receipt)
            order by p.completedAt desc, p.id
            """)
    Page<Putaway> list(@Param("warehouse") UUID warehouseId, @Param("receipt") UUID receiptId, Pageable pageable);
}
