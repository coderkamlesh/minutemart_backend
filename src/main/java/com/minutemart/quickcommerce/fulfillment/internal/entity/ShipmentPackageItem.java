package com.minutemart.quickcommerce.fulfillment.internal.entity;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PackageLine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "shipment_package_item", schema = "fulfillment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShipmentPackageItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "package_id", updatable = false)
    private UUID packageId;
    @Column(name = "allocation_id", updatable = false)
    private UUID allocationId;
    @Column(name = "sku_id", updatable = false)
    private UUID skuId;
    @Column(name = "batch_id", updatable = false)
    private UUID batchId;
    @Column(name = "bin_id", updatable = false)
    private UUID binId;
    @Column(name = "quantity", updatable = false)
    private long quantity;

    public ShipmentPackageItem(UUID packageId, PackageLine line) {
        this.packageId = packageId;
        allocationId = line.allocationId();
        skuId = line.skuId();
        batchId = line.batchId();
        binId = line.binId();
        quantity = line.quantity();
    }

    public PackageLine line() {
        return new PackageLine(allocationId, skuId, batchId, binId, quantity);
    }
}
