package com.minutemart.quickcommerce.pricing.internal.entity;

import com.minutemart.quickcommerce.pricing.internal.enums.PricingErrorCode;
import com.minutemart.quickcommerce.pricing.internal.exception.PricingException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "sku_price", schema = "pricing")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkuPrice {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "scope_id", nullable = false, updatable = false)
    private UUID scopeId;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(nullable = false, updatable = false)
    private long revision;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private Instant effectiveFrom;

    @Column(name = "effective_until")
    private Instant effectiveUntil;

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

    public SkuPrice(UUID scopeId, UUID storeId, UUID skuId, long revision, BigDecimal amount,
            Instant effectiveFrom, Instant effectiveUntil, UUID actor, Instant now) {
        validateTerms(amount, effectiveFrom, effectiveUntil);
        if (scopeId == null || storeId == null || skuId == null || revision <= 0 || actor == null || now == null) {
            throw invalid();
        }
        this.scopeId = scopeId;
        this.storeId = storeId;
        this.skuId = skuId;
        this.revision = revision;
        this.amount = normalizeAmount(amount);
        currency = "INR";
        this.effectiveFrom = effectiveFrom;
        this.effectiveUntil = effectiveUntil;
        createdBy = actor;
        updatedBy = actor;
        createdAt = now;
        updatedAt = now;
    }

    public static void validateTerms(BigDecimal amount, Instant effectiveFrom, Instant effectiveUntil) {
        normalizeAmount(amount);
        if (effectiveFrom == null || (effectiveUntil != null && !effectiveUntil.isAfter(effectiveFrom))) {
            throw invalid();
        }
    }

    public void requireVersion(long expected) {
        if (version != expected) {
            throw new PricingException(HttpStatus.CONFLICT, PricingErrorCode.PRICE_VERSION_CONFLICT);
        }
    }

    public void end(Instant until, UUID actor, Instant now) {
        if (until == null || actor == null || now == null || !until.isAfter(effectiveFrom)) {
            throw invalid();
        }
        if (effectiveUntil != null && !until.isBefore(effectiveUntil)) {
            throw new PricingException(HttpStatus.CONFLICT, PricingErrorCode.PRICE_END_CONFLICT);
        }
        effectiveUntil = until;
        updatedBy = actor;
        updatedAt = now;
    }

    private static BigDecimal normalizeAmount(BigDecimal value) {
        if (value == null || value.signum() <= 0 || value.scale() > 2
                || (long) value.precision() - value.scale() > 10) {
            throw invalid();
        }
        return value.setScale(2);
    }

    private static PricingException invalid() {
        return new PricingException(HttpStatus.BAD_REQUEST, PricingErrorCode.PRICE_INVALID);
    }
}
