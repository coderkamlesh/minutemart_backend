package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.PutawayStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "putaway", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Putaway {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "goods_receipt_id", nullable = false, updatable = false)
    private UUID goodsReceiptId;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false, length = 64)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 24)
    private PutawayStatus status;

    @Column(name = "completed_by", nullable = false, updatable = false)
    private UUID completedBy;

    @Column(name = "completed_at", nullable = false, updatable = false)
    private Instant completedAt;

    @Column(name = "handover_published_at")
    private Instant handoverPublishedAt;

    public Putaway(UUID warehouseId, UUID receiptId, String key, String hash, UUID actor) {
        this.warehouseId = warehouseId;
        goodsReceiptId = receiptId;
        idempotencyKey = key;
        requestHash = hash;
        status = PutawayStatus.COMPLETED;
        completedBy = actor;
        completedAt = Instant.now();
    }

    public void markHandoverPublished() {
        handoverPublishedAt = Instant.now();
    }

    public void requireMatchingRequest(String hash) {
        if (!requestHash.equals(hash)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.PUTAWAY_KEY_CONFLICT);
        }
    }
}
