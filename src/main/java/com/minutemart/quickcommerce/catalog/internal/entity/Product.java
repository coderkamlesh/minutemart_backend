package com.minutemart.quickcommerce.catalog.internal.entity;

import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "product", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product {

    private static final String DEFAULT_COUNTRY = "IN";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "brand_id")
    private UUID brandId;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "slug", nullable = false, unique = true, length = 220)
    private String slug;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_type", nullable = false, length = 32)
    private ProductType productType = ProductType.PHYSICAL;

    @Column(name = "manufacturer", length = 150)
    private String manufacturer;

    @Column(name = "country_of_origin", nullable = false, length = 2)
    private String countryOfOrigin = DEFAULT_COUNTRY;

    @Column(name = "tax_category_id")
    private UUID taxCategoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ProductStatus status = ProductStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Product(
            UUID categoryId,
            UUID brandId,
            String name,
            String slug,
            String description,
            ProductType productType,
            String manufacturer,
            String countryOfOrigin,
            UUID taxCategoryId,
            ProductStatus status,
            Instant now) {
        this.categoryId = Objects.requireNonNull(categoryId, "Category ID is required.");
        this.brandId = brandId;
        this.name = normalizeRequired(name, "Product name is required.");
        this.slug = normalizeSlug(slug);
        this.description = normalizeOptional(description);
        this.productType = productType == null ? ProductType.PHYSICAL : productType;
        this.manufacturer = normalizeOptional(manufacturer);
        this.countryOfOrigin = normalizeCountryCode(countryOfOrigin);
        this.taxCategoryId = taxCategoryId;
        this.status = status == null ? ProductStatus.ACTIVE : status;
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void update(
            UUID categoryId,
            UUID brandId,
            String name,
            String slug,
            String description,
            ProductType productType,
            String manufacturer,
            String countryOfOrigin,
            UUID taxCategoryId,
            ProductStatus status,
            Instant now) {
        this.categoryId = Objects.requireNonNull(categoryId, "Category ID is required.");
        this.brandId = brandId;
        this.name = normalizeRequired(name, "Product name is required.");
        this.slug = normalizeSlug(slug);
        this.description = normalizeOptional(description);
        this.productType = productType == null ? this.productType : productType;
        this.manufacturer = normalizeOptional(manufacturer);
        this.countryOfOrigin = normalizeCountryCode(countryOfOrigin);
        this.taxCategoryId = taxCategoryId;
        this.status = status == null ? this.status : status;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    private static String normalizeRequired(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String normalizeSlug(String slug) {
        return normalizeRequired(slug, "Product slug is required.").toLowerCase(Locale.ROOT);
    }

    private static String normalizeCountryCode(String value) {
        String normalized = (value == null || value.isBlank())
                ? DEFAULT_COUNTRY
                : value.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("^[A-Z]{2}$")) {
            throw new IllegalArgumentException("Country of origin must be a valid ISO 3166-1 alpha-2 code.");
        }
        return normalized;
    }
}
