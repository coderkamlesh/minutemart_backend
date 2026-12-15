package com.minutemart.quickcommerce.serviceability.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "coverage_scope", schema = "serviceability")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CoverageScope {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "country_code", nullable = false, updatable = false, length = 2)
    private String countryCode;

    @Column(name = "postal_code", nullable = false, updatable = false, length = 6)
    private String postalCode;

    @Column(nullable = false)
    private long revision;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void advance(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("Coverage revision time is required.");
        }
        revision++;
        updatedAt = now;
    }
}
