package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.inventory.internal.enums.InventoryStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "inventory_batch", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryBatch {
    @Id
    private UUID id;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "batch_number", nullable = false, updatable = false, length = 80)
    private String batchNumber;

    @Column(name = "manufacture_date", updatable = false)
    private LocalDate manufactureDate;

    @Column(name = "expiry_date", updatable = false)
    private LocalDate expiryDate;

    @Column(name = "unit_cost", nullable = false, updatable = false, precision = 16, scale = 2)
    private BigDecimal unitCost;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "pack_volume_m3", nullable = false, updatable = false, precision = 27, scale = 15)
    private BigDecimal packVolumeM3;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private InventoryStatus status;
}
