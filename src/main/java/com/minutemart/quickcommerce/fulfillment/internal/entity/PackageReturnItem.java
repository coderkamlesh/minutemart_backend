package com.minutemart.quickcommerce.fulfillment.internal.entity;

import com.minutemart.quickcommerce.fulfillment.internal.dto.ReturnInspectionReceipt;
import com.minutemart.quickcommerce.fulfillment.internal.enums.ReturnOutcome;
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
import lombok.NoArgsConstructor;

@Entity
@Table(name = "package_return_item", schema = "fulfillment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PackageReturnItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "package_id", updatable = false)
    private UUID packageId;
    @Column(name = "package_item_id", updatable = false)
    private UUID packageItemId;
    @Column(name = "sku_id", updatable = false)
    private UUID skuId;
    @Column(name = "batch_id", updatable = false)
    private UUID batchId;
    @Column(name = "bin_id", updatable = false)
    private UUID binId;
    @Column(updatable = false)
    private long quantity;
    @Enumerated(EnumType.STRING)
    @Column(updatable = false, length = 16)
    private ReturnOutcome outcome;
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public PackageReturnItem(UUID packageId, ShipmentPackageItem item, ReturnOutcome outcome,
                             UUID binId, long quantity, Instant now) {
        this.packageId = packageId;
        packageItemId = item.getId();
        skuId = item.getSkuId();
        batchId = item.getBatchId();
        this.binId = binId;
        this.quantity = quantity;
        this.outcome = outcome;
        createdAt = now;
    }

    public UUID id() {
        return id;
    }

    public ReturnInspectionReceipt.Line receipt() {
        return new ReturnInspectionReceipt.Line(id, packageItemId, outcome, quantity, binId);
    }
}
