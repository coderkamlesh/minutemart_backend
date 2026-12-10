package com.minutemart.quickcommerce.catalog.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "product_compliance", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductCompliance {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "product_id", nullable = false, unique = true, updatable = false)
    private UUID productId;

    @Column(name = "license_number", length = 100)
    private String licenseNumber;

    @Column(name = "ingredients", columnDefinition = "TEXT")
    private String ingredients;

    @Column(name = "allergens", length = 500)
    private String allergens;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "nutritional_information", nullable = false, columnDefinition = "jsonb")
    private Map<String, String> nutritionalInformation = new LinkedHashMap<>();

    @Column(name = "storage_instructions", length = 500)
    private String storageInstructions;

    @Column(name = "warnings", length = 500)
    private String warnings;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ProductCompliance(
            UUID productId,
            String licenseNumber,
            String ingredients,
            String allergens,
            Map<String, String> nutritionalInformation,
            String storageInstructions,
            String warnings,
            Instant now) {
        this.productId = Objects.requireNonNull(productId, "Product ID is required.");
        applyDetails(licenseNumber, ingredients, allergens, nutritionalInformation, storageInstructions, warnings);
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void update(
            String licenseNumber,
            String ingredients,
            String allergens,
            Map<String, String> nutritionalInformation,
            String storageInstructions,
            String warnings,
            Instant now) {
        applyDetails(licenseNumber, ingredients, allergens, nutritionalInformation, storageInstructions, warnings);
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public Map<String, String> getNutritionalInformation() {
        return Map.copyOf(nutritionalInformation);
    }

    private void applyDetails(
            String licenseNumber,
            String ingredients,
            String allergens,
            Map<String, String> nutritionalInformation,
            String storageInstructions,
            String warnings) {
        this.licenseNumber = normalizeOptional(licenseNumber);
        this.ingredients = normalizeOptional(ingredients);
        this.allergens = normalizeOptional(allergens);
        this.nutritionalInformation = normalizeNutrition(nutritionalInformation);
        this.storageInstructions = normalizeOptional(storageInstructions);
        this.warnings = normalizeOptional(warnings);
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static Map<String, String> normalizeNutrition(Map<String, String> input) {
        Map<String, String> result = new LinkedHashMap<>();
        if (input == null || input.isEmpty()) {
            return result;
        }
        for (Map.Entry<String, String> entry : input.entrySet()) {
            if (entry.getKey() != null && !entry.getKey().isBlank()
                    && entry.getValue() != null && !entry.getValue().isBlank()) {
                result.put(entry.getKey().trim(), entry.getValue().trim());
            }
        }
        return result;
    }
}
