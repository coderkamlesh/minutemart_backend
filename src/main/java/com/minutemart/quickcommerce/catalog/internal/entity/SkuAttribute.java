package com.minutemart.quickcommerce.catalog.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "sku_attribute", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkuAttribute {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "attribute_id", nullable = false, updatable = false)
    private UUID attributeId;

    @Column(name = "attribute_value", nullable = false, length = 255)
    private String attributeValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public SkuAttribute(UUID skuId, UUID attributeId, String attributeValue, Instant now) {
        this.skuId = Objects.requireNonNull(skuId, "SKU ID is required.");
        this.attributeId = Objects.requireNonNull(attributeId, "Attribute ID is required.");
        this.attributeValue = normalizeValue(attributeValue);
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void updateValue(String attributeValue, Instant now) {
        this.attributeValue = normalizeValue(attributeValue);
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    private static String normalizeValue(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Attribute value is required.");
        }
        return value.trim();
    }
}
