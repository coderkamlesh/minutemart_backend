package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnAction;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "supplier_return_status_history", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupplierReturnStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "supplier_return_id", nullable = false, updatable = false)
    private UUID supplierReturnId;

    @Column(name = "return_version", nullable = false, updatable = false)
    private long returnVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", updatable = false, length = 24)
    private SupplierReturnStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, updatable = false, length = 24)
    private SupplierReturnStatus newStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 24)
    private SupplierReturnAction action;

    @Column(name = "supplier_return_item_id", updatable = false)
    private UUID supplierReturnItemId;

    @Column(updatable = false)
    private Integer quantity;

    @Column(name = "credit_note_reference", updatable = false, length = 100)
    private String creditNoteReference;

    @Column(name = "credit_amount", updatable = false, precision = 26, scale = 2)
    private BigDecimal creditAmount;

    @Column(updatable = false, length = 500)
    private String reason;

    @Column(name = "changed_by", nullable = false, updatable = false)
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    public SupplierReturnStatusHistory(SupplierReturn record, SupplierReturnStatus previous,
            SupplierReturnAction action, String reason) {
        supplierReturnId = record.getId();
        returnVersion = record.getVersion();
        previousStatus = previous;
        newStatus = record.getStatus();
        this.action = action;
        this.reason = reason;
        changedBy = record.getUpdatedBy();
        changedAt = record.getUpdatedAt();
    }

    public static SupplierReturnStatusHistory settlement(SupplierReturn record, UUID itemId, int quantity,
            String reference, BigDecimal amount) {
        var action = reference == null ? SupplierReturnAction.REPLACEMENT_LINKED : SupplierReturnAction.CREDIT_RECORDED;
        var entry = new SupplierReturnStatusHistory(record, SupplierReturnStatus.DISPATCHED, action, null);
        entry.supplierReturnItemId = itemId;
        entry.quantity = quantity;
        entry.creditNoteReference = reference;
        entry.creditAmount = amount;
        return entry;
    }
}
