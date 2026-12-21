package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.StockMovement;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementReferenceType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {
    Optional<StockMovement> findByReferenceTypeAndReferenceId(MovementReferenceType type, UUID referenceId);
}
