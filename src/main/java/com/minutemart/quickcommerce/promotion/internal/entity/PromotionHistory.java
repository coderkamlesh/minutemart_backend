package com.minutemart.quickcommerce.promotion.internal.entity;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionHistoryAction;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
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
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "promotion_history", schema = "promotion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PromotionHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "promotion_id", nullable = false, updatable = false)
    private UUID promotionId;

    @Column(nullable = false, updatable = false)
    private long sequence;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private PromotionHistoryAction action;

    @Column(nullable = false, updatable = false, length = 120)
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

    @Column(name = "effective_until", updatable = false)
    private Instant effectiveUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private PromotionStatus status;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private UUID actorId;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    public PromotionHistory(Promotion promotion, PromotionHistoryAction action, long sequence, UUID actorId,
            Instant recordedAt) {
        if (promotion == null || promotion.getId() == null || action == null || sequence <= 0 || actorId == null
                || recordedAt == null) {
            throw new IllegalArgumentException("Promotion history entry is incomplete.");
        }
        this.promotionId = promotion.getId();
        this.sequence = sequence;
        this.action = action;
        this.name = promotion.getName();
        this.discountType = promotion.getDiscountType();
        this.discountValue = promotion.getDiscountValue();
        this.maxDiscount = promotion.getMaxDiscount();
        this.currency = promotion.getCurrency();
        this.effectiveFrom = promotion.getEffectiveFrom();
        this.effectiveUntil = promotion.getEffectiveUntil();
        this.status = promotion.getStatus();
        this.actorId = actorId;
        this.recordedAt = recordedAt;
    }
}
