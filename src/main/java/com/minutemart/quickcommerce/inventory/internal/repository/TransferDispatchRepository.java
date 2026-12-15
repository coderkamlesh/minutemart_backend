package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferDispatchRepository extends JpaRepository<TransferDispatch, UUID> {
    List<TransferDispatch> findByTransferIdOrderByDispatchedAtAsc(UUID transferId);

    Optional<TransferDispatch> findByTransferIdAndIdempotencyKey(UUID transferId, String key);
}
