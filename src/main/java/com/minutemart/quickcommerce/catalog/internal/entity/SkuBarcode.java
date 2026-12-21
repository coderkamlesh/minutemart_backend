package com.minutemart.quickcommerce.catalog.internal.entity;

import com.minutemart.quickcommerce.catalog.internal.enums.BarcodeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "sku_barcode", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkuBarcode {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "barcode", nullable = false, unique = true, length = 64)
    private String barcode;

    @Enumerated(EnumType.STRING)
    @Column(name = "barcode_type", nullable = false, length = 32)
    private BarcodeType barcodeType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public SkuBarcode(UUID skuId, String barcode, BarcodeType barcodeType, Instant now) {
        this.skuId = Objects.requireNonNull(skuId, "SKU ID is required.");
        if (barcode == null || barcode.isBlank()) {
            throw new IllegalArgumentException("Barcode is required.");
        }
        this.barcode = barcode.trim();
        this.barcodeType = Objects.requireNonNull(barcodeType, "Barcode type is required.");
        this.createdAt = Objects.requireNonNull(now, "Timestamp is required.");
    }
}
