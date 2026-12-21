package com.minutemart.quickcommerce.pricing.internal.entity;

import com.minutemart.quickcommerce.pricing.internal.enums.PriceHistoryAction;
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
@Table(name = "sku_price_history", schema = "pricing")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkuPriceHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "price_id", nullable = false, updatable = false)
    private UUID priceId;

    @Column(nullable = false, updatable = false)
    private long revision;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private PriceHistoryAction action;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private Instant effectiveFrom;

    @Column(name = "effective_until", updatable = false)
    private Instant effectiveUntil;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private UUID actorId;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    public SkuPriceHistory(SkuPrice price, PriceHistoryAction action, UUID actorId, Instant recordedAt) {
        this.priceId = price.getId();
        this.revision = price.getRevision();
        this.action = action;
        this.amount = price.getAmount();
        this.currency = price.getCurrency();
        this.effectiveFrom = price.getEffectiveFrom();
        this.effectiveUntil = price.getEffectiveUntil();
        this.actorId = actorId;
        this.recordedAt = recordedAt;
    }
}
