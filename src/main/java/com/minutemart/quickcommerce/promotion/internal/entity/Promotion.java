package com.minutemart.quickcommerce.promotion.internal.entity;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionErrorCode;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import com.minutemart.quickcommerce.promotion.internal.exception.PromotionException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "promotion", schema = "promotion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Promotion {
    private static final int MAX_NAME_LENGTH = 120;
    private static final BigDecimal MAX_PERCENTAGE = new BigDecimal("100.00");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(nullable = false, length = MAX_NAME_LENGTH)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, updatable = false, length = 16)
    private DiscountType discountType;

    @Column(name = "discount_value", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal discountValue;

    @Column(name = "max_discount", updatable = false, precision = 12, scale = 2)
    private BigDecimal maxDiscount;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private Instant effectiveFrom;

    @Column(name = "effective_until")
    private Instant effectiveUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PromotionStatus status;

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

    public Promotion(UUID storeId, UUID skuId, String name, DiscountType discountType, BigDecimal discountValue,
            BigDecimal maxDiscount, Instant effectiveFrom, Instant effectiveUntil, UUID actor, Instant now) {
        validateDetails(name, discountType, discountValue, maxDiscount, effectiveFrom, effectiveUntil);
        if (storeId == null || skuId == null || actor == null || now == null) {
            throw invalid();
        }
        this.storeId = storeId;
        this.skuId = skuId;
        this.name = name.trim();
        this.discountType = discountType;
        this.discountValue = normalizeAmount(discountValue);
        this.maxDiscount = maxDiscount == null ? null : normalizeAmount(maxDiscount);
        currency = "INR";
        this.effectiveFrom = effectiveFrom;
        this.effectiveUntil = effectiveUntil;
        status = PromotionStatus.ENABLED;
        createdBy = actor;
        updatedBy = actor;
        createdAt = now;
        updatedAt = now;
    }

    public static void validateDetails(String name, DiscountType discountType, BigDecimal discountValue,
            BigDecimal maxDiscount, Instant effectiveFrom, Instant effectiveUntil) {
        if (name == null || name.isBlank() || name.trim().length() > MAX_NAME_LENGTH || discountType == null) {
            throw invalid();
        }
        BigDecimal value = normalizeAmount(discountValue);
        if (discountType == DiscountType.PERCENTAGE) {
            if (value.compareTo(MAX_PERCENTAGE) > 0) {
                throw invalid();
            }
            if (maxDiscount != null) {
                normalizeAmount(maxDiscount);
            }
        } else if (maxDiscount != null) {
            throw invalid();
        }
        if (effectiveFrom == null || (effectiveUntil != null && !effectiveUntil.isAfter(effectiveFrom))) {
            throw invalid();
        }
    }

    public void requireVersion(long expected) {
        if (version != expected) {
            throw new PromotionException(HttpStatus.CONFLICT, PromotionErrorCode.PROMOTION_VERSION_CONFLICT);
        }
    }

    public void end(Instant until, UUID actor, Instant now) {
        if (until == null || actor == null || now == null || !until.isAfter(effectiveFrom)) {
            throw invalid();
        }
        requireEnabled();
        if (effectiveUntil != null && !until.isBefore(effectiveUntil)) {
            throw new PromotionException(HttpStatus.CONFLICT, PromotionErrorCode.PROMOTION_END_CONFLICT);
        }
        effectiveUntil = until;
        updatedBy = actor;
        updatedAt = now;
    }

    public void disable(UUID actor, Instant now) {
        if (actor == null || now == null) {
            throw invalid();
        }
        if (status == PromotionStatus.DISABLED) {
            throw new PromotionException(HttpStatus.CONFLICT, PromotionErrorCode.PROMOTION_STATE_CONFLICT);
        }
        status = PromotionStatus.DISABLED;
        updatedBy = actor;
        updatedAt = now;
    }

    private void requireEnabled() {
        if (status == PromotionStatus.DISABLED) {
            throw new PromotionException(HttpStatus.CONFLICT, PromotionErrorCode.PROMOTION_STATE_CONFLICT);
        }
    }

    private static BigDecimal normalizeAmount(BigDecimal value) {
        if (value == null || value.signum() <= 0 || value.scale() > 2
                || (long) value.precision() - value.scale() > 10) {
            throw invalid();
        }
        return value.setScale(2);
    }

    private static PromotionException invalid() {
        return new PromotionException(HttpStatus.BAD_REQUEST, PromotionErrorCode.PROMOTION_INVALID);
    }
}
