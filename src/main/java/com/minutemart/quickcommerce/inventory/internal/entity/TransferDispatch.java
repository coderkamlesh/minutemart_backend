package com.minutemart.quickcommerce.inventory.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "transfer_dispatch", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransferDispatch {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "transfer_id", nullable = false)
    private UUID transferId;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "dispatched_by", nullable = false)
    private UUID dispatchedBy;

    @Column(name = "dispatched_at", nullable = false)
    private Instant dispatchedAt;

    public TransferDispatch(UUID transferId, String key, String hash, UUID actor) {
        this.transferId = transferId;
        idempotencyKey = key;
        requestHash = hash;
        dispatchedBy = actor;
        dispatchedAt = Instant.now();
    }
}
