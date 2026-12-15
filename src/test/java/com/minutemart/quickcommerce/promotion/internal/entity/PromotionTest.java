package com.minutemart.quickcommerce.promotion.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionErrorCode;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import com.minutemart.quickcommerce.promotion.internal.exception.PromotionException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PromotionTest {
    private static final Instant START = Instant.parse("2030-01-01T00:00:00Z");
    private static final Instant LATER = Instant.parse("2030-01-15T00:00:00Z");
    private static final Instant NEXT = Instant.parse("2030-02-01T00:00:00Z");
    private static final Instant NOW = Instant.parse("2029-12-01T00:00:00Z");
    private final UUID actor = UUID.randomUUID();

    private Promotion promotion(String name, DiscountType type, BigDecimal value, BigDecimal cap, Instant from,
            Instant until) {
        return new Promotion(UUID.randomUUID(), UUID.randomUUID(), name, type, value, cap, from, until, actor, NOW);
    }

    private Promotion flat(String value) {
        return promotion(" Flat offer ", DiscountType.FLAT, new BigDecimal(value), null, START, null);
    }

    @Test
    void schedulesEnabledNormalizedRulesInInr() {
        var row = promotion("  Weekend 10%  ", DiscountType.PERCENTAGE, new BigDecimal("10"),
                new BigDecimal("20.5"), START, null);
        assertThat(row.getName()).isEqualTo("Weekend 10%");
        assertThat(row.getDiscountType()).isEqualTo(DiscountType.PERCENTAGE);
        assertThat(row.getDiscountValue()).isEqualByComparingTo("10.00");
        assertThat(row.getDiscountValue().scale()).isEqualTo(2);
        assertThat(row.getMaxDiscount()).isEqualByComparingTo("20.50");
        assertThat(row.getCurrency()).isEqualTo("INR");
        assertThat(row.getStatus()).isEqualTo(PromotionStatus.ENABLED);
        assertThat(row.getCreatedBy()).isEqualTo(actor);
        assertThat(row.getEffectiveUntil()).isNull();

        var flat = flat("4");
        assertThat(flat.getName()).isEqualTo("Flat offer");
        assertThat(flat.getDiscountValue()).isEqualByComparingTo("4.00");
        assertThat(flat.getMaxDiscount()).isNull();
    }

    @Test
    void rejectsInvalidRulesNamesAndIntervals() {
        BigDecimal ten = new BigDecimal("10.00");
        assertInvalid(() -> promotion(null, DiscountType.FLAT, ten, null, START, null));
        assertInvalid(() -> promotion("   ", DiscountType.FLAT, ten, null, START, null));
        assertInvalid(() -> promotion("x".repeat(121), DiscountType.FLAT, ten, null, START, null));
        assertInvalid(() -> promotion("Offer", null, ten, null, START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, null, null, START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, BigDecimal.ZERO, null, START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, new BigDecimal("-1.00"), null, START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, new BigDecimal("1.001"), null, START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, new BigDecimal("10000000000.00"), null, START,
                null));
        assertInvalid(() -> promotion("Offer", DiscountType.PERCENTAGE, new BigDecimal("100.01"), null, START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, ten, new BigDecimal("5.00"), START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.PERCENTAGE, ten, BigDecimal.ZERO, START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.PERCENTAGE, ten, new BigDecimal("1.001"), START, null));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, ten, null, null, null));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, ten, null, START, START));
        assertInvalid(() -> promotion("Offer", DiscountType.FLAT, ten, null, START, START.minusSeconds(1)));

        var hundred = promotion("Offer", DiscountType.PERCENTAGE, new BigDecimal("100"), new BigDecimal("0.01"), START,
                null);
        assertThat(hundred.getDiscountValue()).isEqualByComparingTo("100.00");
        var withEnd = promotion("Offer", DiscountType.PERCENTAGE, ten, new BigDecimal("0.01"), START, NEXT);
        assertThat(withEnd.getEffectiveUntil()).isEqualTo(NEXT);
    }

    @Test
    void endSetsOrShortensIntervalButNeverReopensIt() {
        var open = flat("4.00");
        open.end(NEXT, UUID.randomUUID(), LATER);
        assertThat(open.getEffectiveUntil()).isEqualTo(NEXT);
        assertThat(open.getUpdatedAt()).isEqualTo(LATER);
        open.end(LATER, actor, LATER);
        assertThat(open.getEffectiveUntil()).isEqualTo(LATER);
        assertConflict(() -> open.end(NEXT, actor, LATER), PromotionErrorCode.PROMOTION_END_CONFLICT,
                HttpStatus.CONFLICT);
        assertInvalid(() -> flat("4.00").end(START, actor, LATER));

        var scheduled = promotion("Offer", DiscountType.FLAT, new BigDecimal("4.00"), null, START, NEXT);
        assertConflict(() -> scheduled.end(NEXT, actor, LATER), PromotionErrorCode.PROMOTION_END_CONFLICT,
                HttpStatus.CONFLICT);
        scheduled.end(LATER, actor, LATER);
        assertThat(scheduled.getEffectiveUntil()).isEqualTo(LATER);
    }

    @Test
    void disabledPromotionIsTerminalAndCannotBeEnded() {
        var row = flat("4.00");
        var actor2 = UUID.randomUUID();
        row.disable(actor2, LATER);
        assertThat(row.getStatus()).isEqualTo(PromotionStatus.DISABLED);
        assertThat(row.getUpdatedBy()).isEqualTo(actor2);
        assertConflict(() -> row.disable(actor2, LATER), PromotionErrorCode.PROMOTION_STATE_CONFLICT,
                HttpStatus.CONFLICT);
        assertConflict(() -> row.end(NEXT, actor2, LATER), PromotionErrorCode.PROMOTION_STATE_CONFLICT,
                HttpStatus.CONFLICT);

        var endedThenDisabled = flat("4.00");
        endedThenDisabled.end(NEXT, actor, LATER);
        endedThenDisabled.disable(actor, LATER);
        assertThat(endedThenDisabled.getStatus()).isEqualTo(PromotionStatus.DISABLED);
    }

    @Test
    void staleVersionIsAConflict() {
        var row = flat("4.00");
        row.requireVersion(0);
        assertConflict(() -> row.requireVersion(1), PromotionErrorCode.PROMOTION_VERSION_CONFLICT,
                HttpStatus.CONFLICT);
    }

    private static void assertInvalid(ThrowingCallable call) {
        assertConflict(call, PromotionErrorCode.PROMOTION_INVALID, HttpStatus.BAD_REQUEST);
    }

    private static void assertConflict(ThrowingCallable call, PromotionErrorCode code, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(PromotionException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(code);
            assertThat(ex.getStatus()).isEqualTo(status);
        });
    }
}
