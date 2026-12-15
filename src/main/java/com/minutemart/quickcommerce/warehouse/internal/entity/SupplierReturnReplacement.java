package com.minutemart.quickcommerce.warehouse.internal.entity;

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
@Table(name = "supplier_return_replacement", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupplierReturnReplacement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "supplier_return_item_id", nullable = false, updatable = false)
    private UUID supplierReturnItemId;

    @Column(name = "replacement_receipt_item_id", nullable = false, updatable = false)
    private UUID replacementReceiptItemId;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "linked_by", nullable = false, updatable = false)
    private UUID linkedBy;

    @Column(name = "linked_at", nullable = false, updatable = false)
    private Instant linkedAt;

    public SupplierReturnReplacement(UUID itemId, UUID batchId, int quantity, UUID actor) {
        supplierReturnItemId = itemId;
        replacementReceiptItemId = batchId;
        this.quantity = quantity;
        linkedBy = actor;
        linkedAt = Instant.now();
    }
}
