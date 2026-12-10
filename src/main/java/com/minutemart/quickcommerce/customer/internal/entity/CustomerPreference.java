package com.minutemart.quickcommerce.customer.internal.entity;

import com.minutemart.quickcommerce.customer.internal.enums.DietaryPreference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "customer_preference", schema = "customer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CustomerPreference {

    public static final String DEFAULT_LANGUAGE = "en";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "customer_id", nullable = false, unique = true, updatable = false)
    private UUID customerId;

    @Column(name = "preferred_language", nullable = false, length = 16)
    private String preferredLanguage = DEFAULT_LANGUAGE;

    @Column(name = "marketing_opt_in", nullable = false)
    private boolean marketingOptIn;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dietary_preferences", nullable = false, columnDefinition = "jsonb")
    private List<DietaryPreference> dietaryPreferences = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public CustomerPreference(
            UUID customerId,
            String preferredLanguage,
            boolean marketingOptIn,
            List<DietaryPreference> dietaryPreferences,
            Instant now) {
        this.customerId = Objects.requireNonNull(customerId, "Customer ID is required.");
        this.preferredLanguage = normalizeLanguage(preferredLanguage);
        this.marketingOptIn = marketingOptIn;
        this.dietaryPreferences = normalizeDietaryPreferences(dietaryPreferences);
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void update(
            String preferredLanguage,
            boolean marketingOptIn,
            List<DietaryPreference> dietaryPreferences,
            Instant now) {
        this.preferredLanguage = normalizeLanguage(preferredLanguage);
        this.marketingOptIn = marketingOptIn;
        this.dietaryPreferences = normalizeDietaryPreferences(dietaryPreferences);
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public List<DietaryPreference> getDietaryPreferences() {
        return List.copyOf(dietaryPreferences);
    }

    private static String normalizeLanguage(String value) {
        String normalized = (value == null || value.isBlank()) ? DEFAULT_LANGUAGE : value.trim();
        if (!normalized.matches("^[a-z]{2}(-[A-Z]{2})?$")) {
            throw new IllegalArgumentException("Preferred language must be a valid language code.");
        }
        return normalized;
    }

    private static List<DietaryPreference> normalizeDietaryPreferences(List<DietaryPreference> preferences) {
        if (preferences == null || preferences.isEmpty()) {
            return new ArrayList<>();
        }
        LinkedHashSet<DietaryPreference> unique = new LinkedHashSet<>();
        for (DietaryPreference preference : preferences) {
            if (preference != null) {
                unique.add(preference);
            }
        }
        return new ArrayList<>(unique);
    }
}
