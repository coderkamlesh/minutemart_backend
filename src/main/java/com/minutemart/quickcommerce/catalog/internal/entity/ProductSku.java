package com.minutemart.quickcommerce.catalog.internal.entity;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogErrorCode;
import com.minutemart.quickcommerce.catalog.internal.exception.CatalogException;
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
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "product_sku", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductSku {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "sku_code", nullable = false, unique = true, length = 64)
    private String skuCode;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "pack_quantity", nullable = false, precision = 10, scale = 3)
    private BigDecimal packQuantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_of_measure", nullable = false, length = 16)
    private UnitOfMeasure unitOfMeasure;

    @Column(name = "net_weight", precision = 10, scale = 3)
    private BigDecimal netWeight;

    @Column(name = "gross_weight", precision = 10, scale = 3)
    private BigDecimal grossWeight;

    @Column(name = "pack_length_cm", precision = 8, scale = 3)
    private BigDecimal packLengthCm;

    @Column(name = "pack_width_cm", precision = 8, scale = 3)
    private BigDecimal packWidthCm;

    @Column(name = "pack_height_cm", precision = 8, scale = 3)
    private BigDecimal packHeightCm;

    @Column(name = "shelf_life_days")
    private Integer shelfLifeDays;

    @Enumerated(EnumType.STRING)
    @Column(name = "storage_type", nullable = false, length = 32)
    private StorageType storageType = StorageType.AMBIENT;

    @Column(name = "is_perishable", nullable = false)
    private boolean perishable;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private SkuStatus status = SkuStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ProductSku(
            UUID productId,
            String skuCode,
            String name,
            BigDecimal packQuantity,
            UnitOfMeasure unitOfMeasure,
            BigDecimal netWeight,
            BigDecimal grossWeight,
            Integer shelfLifeDays,
            StorageType storageType,
            boolean perishable,
            SkuStatus status,
            Instant now) {
        this.productId = Objects.requireNonNull(productId, "Product ID is required.");
        applyDetails(
                skuCode,
                name,
                packQuantity,
                unitOfMeasure,
                netWeight,
                grossWeight,
                shelfLifeDays,
                storageType,
                perishable,
                status == null ? SkuStatus.ACTIVE : status);
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void update(
            String skuCode,
            String name,
            BigDecimal packQuantity,
            UnitOfMeasure unitOfMeasure,
            BigDecimal netWeight,
            BigDecimal grossWeight,
            Integer shelfLifeDays,
            StorageType storageType,
            boolean perishable,
            SkuStatus status,
            Instant now) {
        applyDetails(
                skuCode,
                name,
                packQuantity,
                unitOfMeasure,
                netWeight,
                grossWeight,
                shelfLifeDays,
                storageType,
                perishable,
                status == null ? this.status : status);
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public void updatePackDimensions(BigDecimal length, BigDecimal width, BigDecimal height) {
        if (length == null && width == null && height == null) {
            return;
        }
        if (length == null || width == null || height == null
                || length.signum() <= 0 || width.signum() <= 0 || height.signum() <= 0) {
            throw new CatalogException(HttpStatus.BAD_REQUEST, CatalogErrorCode.INVALID_PACK_DIMENSIONS);
        }
        packLengthCm = length;
        packWidthCm = width;
        packHeightCm = height;
    }

    private void applyDetails(
            String skuCode,
            String name,
            BigDecimal packQuantity,
            UnitOfMeasure unitOfMeasure,
            BigDecimal netWeight,
            BigDecimal grossWeight,
            Integer shelfLifeDays,
            StorageType storageType,
            boolean perishable,
            SkuStatus status) {
        this.skuCode = normalizeRequired(skuCode, "SKU code is required.").toUpperCase(Locale.ROOT);
        this.name = normalizeRequired(name, "SKU name is required.");
        this.packQuantity = requirePositive(packQuantity, "Pack quantity must be greater than zero.");
        this.unitOfMeasure = Objects.requireNonNull(unitOfMeasure, "Unit of measure is required.");
        this.netWeight = requirePositiveIfPresent(netWeight, "Net weight must be greater than zero.");
        this.grossWeight = requirePositiveIfPresent(grossWeight, "Gross weight must be greater than zero.");
        if (shelfLifeDays != null && shelfLifeDays <= 0) {
            throw new IllegalArgumentException("Shelf life days must be greater than zero.");
        }
        this.shelfLifeDays = shelfLifeDays;
        this.storageType = storageType == null ? StorageType.AMBIENT : storageType;
        this.perishable = perishable;
        this.status = status;
    }

    private static String normalizeRequired(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static BigDecimal requirePositive(BigDecimal value, String message) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    private static BigDecimal requirePositiveIfPresent(BigDecimal value, String message) {
        if (value != null && value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}
