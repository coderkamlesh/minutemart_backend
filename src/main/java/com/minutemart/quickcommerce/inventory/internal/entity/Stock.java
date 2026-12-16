package com.minutemart.quickcommerce.inventory.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "stock", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Stock {
    @Id
    private UUID id;

    @Column(name = "stock_location_id", nullable = false, updatable = false)
    private UUID stockLocationId;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "batch_id", nullable = false, updatable = false)
    private UUID batchId;

    @Column(name = "bin_id", nullable = false, updatable = false)
    private UUID binId;

    @Column(name = "on_hand_quantity", nullable = false)
    private long onHandQuantity;

    @Column(name = "reserved_quantity", nullable = false)
    private long reservedQuantity;

    @Column(name = "blocked_quantity", nullable = false)
    private long blockedQuantity;

    @Version
    private long version;

    public void receive(long quantity, boolean expired) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Putaway quantity must be positive.");
        }
        onHandQuantity = Math.addExact(onHandQuantity, quantity);
        if (expired) {
            blockedQuantity = Math.addExact(blockedQuantity, quantity);
        }
    }

    public void correct(long delta, boolean expired) {
        if (delta == 0 || delta < -(onHandQuantity - reservedQuantity)) {
            throw new IllegalArgumentException("Adjustment would consume reserved or missing stock");
        }
        onHandQuantity = Math.addExact(onHandQuantity, delta);
        blockedQuantity = expired ? onHandQuantity - reservedQuantity
                : Math.min(blockedQuantity, onHandQuantity - reservedQuantity);
    }

    public long freePacks() {
        return onHandQuantity - blockedQuantity - reservedQuantity;
    }

    public void reserveForTransfer(long packs) {
        reserve(packs);
    }

    public void reserve(long packs) {
        if (packs <= 0 || packs > freePacks()) {
            throw new IllegalArgumentException("Insufficient free stock");
        }
        reservedQuantity += packs;
    }

    public void releaseTransfer(long packs, boolean expired) {
        release(packs, expired);
    }

    public void release(long packs, boolean expired) {
        if (packs <= 0 || packs > reservedQuantity) {
            throw new IllegalStateException("Invalid stock reservation");
        }
        reservedQuantity -= packs;
        if (expired) {
            blockExpiredRemainder();
        }
    }

    public void dispatchReserved(long packs) {
        consumeReserved(packs);
    }

    public void consumeReserved(long packs) {
        release(packs, false);
        onHandQuantity -= packs;
    }

    /** Only for locked, expired lots. Existing reservations must be resolved by their owner. */
    public void blockExpiredRemainder() {
        blockedQuantity = onHandQuantity - reservedQuantity;
    }
}
