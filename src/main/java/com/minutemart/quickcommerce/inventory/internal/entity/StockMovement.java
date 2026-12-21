package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.inventory.internal.enums.MovementReferenceType;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "stock_movement", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "stock_id", nullable = false, updatable = false)
    private UUID stockId;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, updatable = false, length = 24)
    private MovementType movementType;

    @Column(nullable = false, updatable = false)
    private long quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "reference_type", nullable = false, updatable = false, length = 24)
    private MovementReferenceType referenceType;

    @Column(name = "reference_id", nullable = false, updatable = false)
    private UUID referenceId;

    @Column(name = "performed_by", nullable = false, updatable = false)
    private UUID performedBy;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    public StockMovement(UUID stockId, MovementType type, UUID referenceId, long quantity, UUID actor, Instant occurredAt) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Movement quantity must be positive.");
        }
        this.stockId = Objects.requireNonNull(stockId);
        movementType = Objects.requireNonNull(type);
        referenceType = type.referenceType();
        this.referenceId = Objects.requireNonNull(referenceId);
        this.quantity = quantity;
        performedBy = Objects.requireNonNull(actor);
        this.occurredAt = Objects.requireNonNull(occurredAt);
        recordedAt = Instant.now();
    }

    public static StockMovement placement(UUID stock, UUID placement, long quantity, UUID actor, Instant time) {
        var movement = new StockMovement(stock, MovementType.TRANSFER_IN, placement, quantity, actor, time);
        movement.referenceType = MovementReferenceType.TRANSFER_PUTAWAY_ITEM;
        return movement;
    }

    public long onHandDelta() {
        return switch (movementType) {
            case PUTAWAY, TRANSFER_IN, ADJUSTMENT_IN, RETURN_IN -> quantity;
            case ORDER_OUT, TRANSFER_OUT, ADJUSTMENT_OUT, DAMAGE_OUT, EXPIRY_OUT, WASTAGE_OUT -> -quantity;
        };
    }
}
