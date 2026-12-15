package com.minutemart.quickcommerce.serviceability.internal.entity;

import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import com.minutemart.quickcommerce.serviceability.internal.enums.ServiceabilityErrorCode;
import com.minutemart.quickcommerce.serviceability.internal.exception.ServiceabilityException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "store_coverage", schema = "serviceability")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreCoverage {
    private static final String SUPPORTED_COUNTRY = "IN";
    private static final Pattern POSTAL_CODE = Pattern.compile("^[1-9][0-9]{5}$");
    private static final int MIN_PRIORITY = 1;
    private static final int MAX_PRIORITY = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "scope_id", nullable = false, updatable = false)
    private UUID scopeId;

    @Column(name = "country_code", nullable = false, updatable = false, length = 2)
    private String countryCode;

    @Column(name = "postal_code", nullable = false, updatable = false, length = 6)
    private String postalCode;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(nullable = false)
    private int priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CoverageStatus status;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    public StoreCoverage(UUID scopeId, String countryCode, String postalCode, UUID storeId, Integer priority,
            UUID actor, Instant now) {
        this.countryCode = normalizeCountryCode(countryCode);
        this.postalCode = normalizePostalCode(postalCode);
        this.priority = requirePriority(priority);
        if (scopeId == null || storeId == null || actor == null || now == null) {
            throw invalid();
        }
        this.scopeId = scopeId;
        this.storeId = storeId;
        status = CoverageStatus.ACTIVE;
        createdBy = actor;
        updatedBy = actor;
        createdAt = now;
        updatedAt = now;
    }

    public static String normalizeCountryCode(String value) {
        String normalized = value == null ? null : value.strip().toUpperCase(Locale.ROOT);
        if (!SUPPORTED_COUNTRY.equals(normalized)) {
            throw invalid();
        }
        return normalized;
    }

    public static String normalizePostalCode(String value) {
        String normalized = value == null ? null : value.strip();
        if (normalized == null || !POSTAL_CODE.matcher(normalized).matches()) {
            throw invalid();
        }
        return normalized;
    }

    public static int requirePriority(Integer value) {
        if (value == null || value < MIN_PRIORITY || value > MAX_PRIORITY) {
            throw invalid();
        }
        return value;
    }

    public void requireVersion(long expected) {
        if (version != expected) {
            throw new ServiceabilityException(HttpStatus.CONFLICT,
                    ServiceabilityErrorCode.COVERAGE_VERSION_CONFLICT);
        }
    }

    public boolean changePriority(Integer priority, UUID actor, Instant now) {
        if (actor == null || now == null) {
            throw invalid();
        }
        int next = requirePriority(priority);
        if (this.priority == next) {
            return false;
        }
        this.priority = next;
        updatedBy = actor;
        updatedAt = now;
        return true;
    }

    public void activate(UUID actor, Instant now) {
        changeStatus(CoverageStatus.ACTIVE, actor, now);
    }

    public void deactivate(UUID actor, Instant now) {
        changeStatus(CoverageStatus.INACTIVE, actor, now);
    }

    private void changeStatus(CoverageStatus target, UUID actor, Instant now) {
        if (actor == null || now == null) {
            throw invalid();
        }
        if (status == target) {
            throw new ServiceabilityException(HttpStatus.CONFLICT, ServiceabilityErrorCode.COVERAGE_STATE_CONFLICT);
        }
        status = target;
        updatedBy = actor;
        updatedAt = now;
    }

    private static ServiceabilityException invalid() {
        return new ServiceabilityException(HttpStatus.BAD_REQUEST, ServiceabilityErrorCode.COVERAGE_INVALID);
    }
}
