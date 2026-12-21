package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "replenishment_request_item", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReplenishmentRequestItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "request_id", nullable = false, updatable = false)
    private UUID requestId;

    @Column(name = "line_number", nullable = false, updatable = false)
    private int lineNumber;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "sku_code", nullable = false, updatable = false, length = 64)
    private String skuCode;

    @Column(name = "sku_name", nullable = false, updatable = false, length = 200)
    private String skuName;

    @Enumerated(EnumType.STRING)
    @Column(name = "storage_type", nullable = false, updatable = false, length = 16)
    private StorageType storageType;

    @Column(name = "requested_quantity", nullable = false, updatable = false)
    private long requestedQuantity;

    @Column(name = "approved_quantity")
    private Long approvedQuantity;

    @Column(name = "decision_reason", length = 500)
    private String decisionReason;

    public ReplenishmentRequestItem(UUID requestId, int lineNumber, SkuSnapshot sku, long quantity) {
        this.requestId = requestId;
        this.lineNumber = lineNumber;
        skuId = sku.id();
        skuCode = sku.skuCode();
        skuName = sku.name();
        storageType = sku.storageType();
        requestedQuantity = quantity;
    }

    public void decide(long quantity, String reason) {
        if (approvedQuantity != null) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_TRANSITION_INVALID);
        }
        if (quantity < 0 || quantity > requestedQuantity) {
            throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.REPLENISHMENT_QUANTITY_INVALID);
        }
        if (quantity < requestedQuantity && (reason == null || reason.isBlank())) {
            throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.REPLENISHMENT_REASON_REQUIRED);
        }
        approvedQuantity = quantity;
        decisionReason = reason == null || reason.isBlank() ? null : reason.strip();
    }
}
