package com.minutemart.quickcommerce.customer.internal.entity;

import com.minutemart.quickcommerce.customer.api.AddressLabel;
import com.minutemart.quickcommerce.customer.api.CustomerAddressSnapshot;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "customer_address", schema = "customer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CustomerAddress {

    private static final BigDecimal MIN_LATITUDE = new BigDecimal("-90");
    private static final BigDecimal MAX_LATITUDE = new BigDecimal("90");
    private static final BigDecimal MIN_LONGITUDE = new BigDecimal("-180");
    private static final BigDecimal MAX_LONGITUDE = new BigDecimal("180");
    private static final String DEFAULT_COUNTRY_CODE = "IN";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "label", nullable = false, length = 32)
    private AddressLabel label;

    @Column(name = "custom_label", length = 50)
    private String customLabel;

    @Column(name = "recipient_name", nullable = false, length = 100)
    private String recipientName;

    @Column(name = "recipient_phone", nullable = false, length = 16)
    private String recipientPhone;

    @Column(name = "address_line_1", nullable = false, length = 255)
    private String addressLine1;

    @Column(name = "address_line_2", length = 255)
    private String addressLine2;

    @Column(name = "landmark", length = 255)
    private String landmark;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "state", nullable = false, length = 100)
    private String state;

    @Column(name = "postal_code", nullable = false, length = 12)
    private String postalCode;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @Column(name = "latitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "delivery_instructions", length = 500)
    private String deliveryInstructions;

    @Column(name = "is_default", nullable = false)
    private boolean defaultAddress;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public CustomerAddress(
            UUID customerId,
            AddressLabel label,
            String customLabel,
            String recipientName,
            String recipientPhone,
            String addressLine1,
            String addressLine2,
            String landmark,
            String city,
            String state,
            String postalCode,
            String countryCode,
            BigDecimal latitude,
            BigDecimal longitude,
            String deliveryInstructions,
            boolean defaultAddress,
            Instant now) {
        this.customerId = Objects.requireNonNull(customerId, "Customer ID is required.");
        applyDetails(
                label,
                customLabel,
                recipientName,
                recipientPhone,
                addressLine1,
                addressLine2,
                landmark,
                city,
                state,
                postalCode,
                countryCode,
                latitude,
                longitude,
                deliveryInstructions);
        this.defaultAddress = defaultAddress;
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void updateDetails(
            AddressLabel label,
            String customLabel,
            String recipientName,
            String recipientPhone,
            String addressLine1,
            String addressLine2,
            String landmark,
            String city,
            String state,
            String postalCode,
            String countryCode,
            BigDecimal latitude,
            BigDecimal longitude,
            String deliveryInstructions,
            Instant now) {
        applyDetails(
                label,
                customLabel,
                recipientName,
                recipientPhone,
                addressLine1,
                addressLine2,
                landmark,
                city,
                state,
                postalCode,
                countryCode,
                latitude,
                longitude,
                deliveryInstructions);
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public void markAsDefault(Instant now) {
        this.defaultAddress = true;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public void unmarkDefault(Instant now) {
        this.defaultAddress = false;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public CustomerAddressSnapshot toSnapshot() {
        return CustomerAddressSnapshot.builder()
                .id(id)
                .customerId(customerId)
                .label(label)
                .customLabel(customLabel)
                .recipientName(recipientName)
                .recipientPhone(recipientPhone)
                .addressLine1(addressLine1)
                .addressLine2(addressLine2)
                .landmark(landmark)
                .city(city)
                .state(state)
                .postalCode(postalCode)
                .countryCode(countryCode)
                .latitude(latitude)
                .longitude(longitude)
                .deliveryInstructions(deliveryInstructions)
                .isDefault(defaultAddress)
                .build();
    }

    private void applyDetails(
            AddressLabel label,
            String customLabel,
            String recipientName,
            String recipientPhone,
            String addressLine1,
            String addressLine2,
            String landmark,
            String city,
            String state,
            String postalCode,
            String countryCode,
            BigDecimal latitude,
            BigDecimal longitude,
            String deliveryInstructions) {
        this.label = Objects.requireNonNull(label, "Address label is required.");
        this.customLabel = this.label == AddressLabel.OTHER ? normalizeOptional(customLabel) : null;
        this.recipientName = normalizeRequired(recipientName, "Recipient name is required.");
        this.recipientPhone = normalizeRequired(recipientPhone, "Recipient phone is required.");
        this.addressLine1 = normalizeRequired(addressLine1, "Address line 1 is required.");
        this.addressLine2 = normalizeOptional(addressLine2);
        this.landmark = normalizeOptional(landmark);
        this.city = normalizeRequired(city, "City is required.");
        this.state = normalizeRequired(state, "State is required.");
        this.postalCode = normalizeRequired(postalCode, "Postal code is required.");
        this.countryCode = normalizeCountryCode(countryCode);
        this.latitude = normalizeCoordinate(latitude, MIN_LATITUDE, MAX_LATITUDE, "Latitude");
        this.longitude = normalizeCoordinate(longitude, MIN_LONGITUDE, MAX_LONGITUDE, "Longitude");
        this.deliveryInstructions = normalizeOptional(deliveryInstructions);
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

    private static String normalizeCountryCode(String value) {
        String normalized = (value == null || value.isBlank())
                ? DEFAULT_COUNTRY_CODE
                : value.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("^[A-Z]{2}$")) {
            throw new IllegalArgumentException("Country code must be a valid ISO 3166-1 alpha-2 code.");
        }
        return normalized;
    }

    private static BigDecimal normalizeCoordinate(
            BigDecimal value, BigDecimal min, BigDecimal max, String fieldName) {
        Objects.requireNonNull(value, fieldName + " is required.");
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException(fieldName + " is out of valid range.");
        }
        return value.setScale(6, RoundingMode.HALF_UP);
    }
}
