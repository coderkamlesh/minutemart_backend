package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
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

@Entity
@Table(name = "purchase_order_status_history", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PurchaseOrderStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "purchase_order_id", nullable = false, updatable = false)
    private UUID purchaseOrderId;

    @Column(name = "order_version", nullable = false, updatable = false)
    private long orderVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", updatable = false, length = 24)
    private PurchaseOrderStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, updatable = false, length = 24)
    private PurchaseOrderStatus newStatus;

    @Column(updatable = false, length = 500)
    private String reason;

    @Column(name = "changed_by", nullable = false, updatable = false)
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    public PurchaseOrderStatusHistory(PurchaseOrder order, PurchaseOrderStatus previous, String reason) {
        purchaseOrderId = order.getId();
        orderVersion = order.getVersion();
        previousStatus = previous;
        newStatus = order.getStatus();
        this.reason = reason;
        changedBy = order.getUpdatedBy();
        changedAt = order.getUpdatedAt();
    }
}
