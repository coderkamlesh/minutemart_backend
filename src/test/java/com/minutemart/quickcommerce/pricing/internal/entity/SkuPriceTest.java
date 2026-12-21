package com.minutemart.quickcommerce.pricing.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.pricing.internal.enums.PricingErrorCode;
import com.minutemart.quickcommerce.pricing.internal.exception.PricingException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class SkuPriceTest {
    private static final Instant START = Instant.parse("2030-01-01T00:00:00Z");
    private static final Instant NEXT = Instant.parse("2030-02-01T00:00:00Z");
    private static final Instant NOW = Instant.parse("2029-12-01T00:00:00Z");
    private final UUID actor = UUID.randomUUID();

    private SkuPrice price(BigDecimal amount, Instant from, Instant until) {
        return new SkuPrice(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1, amount, from, until,
                actor, NOW);
    }

    @Test
    void schedulesNormalizedAmountInInr() {
        var row = price(new BigDecimal("42.5"), START, null);
        assertThat(row.getAmount()).isEqualByComparingTo("42.50");
        assertThat(row.getAmount().scale()).isEqualTo(2);
        assertThat(row.getCurrency()).isEqualTo("INR");
        assertThat(row.getCreatedBy()).isEqualTo(actor);
        assertThat(row.getEffectiveUntil()).isNull();
    }

    @Test
    void rejectsInvalidAmountsAndIntervals() {
        assertInvalid(() -> price(null, START, null));
        assertInvalid(() -> price(BigDecimal.ZERO, START, null));
        assertInvalid(() -> price(new BigDecimal("-1.00"), START, null));
        assertInvalid(() -> price(new BigDecimal("1.001"), START, null));
        assertInvalid(() -> price(new BigDecimal("10000000000.00"), START, null));
        assertInvalid(() -> price(new BigDecimal("10.00"), START, START));
        assertInvalid(() -> price(new BigDecimal("10.00"), null, null));
    }

    @Test
    void endOnlyShortensOnceAndKeepsHistorySnapshotValues() {
        var row = price(new BigDecimal("42.50"), START, null);
        var endedAt = Instant.parse("2030-01-05T00:00:00Z");
        var actor2 = UUID.randomUUID();
        row.end(NEXT, actor2, endedAt);
        assertThat(row.getEffectiveUntil()).isEqualTo(NEXT);
        assertThat(row.getUpdatedBy()).isEqualTo(actor2);
        assertThat(row.getUpdatedAt()).isEqualTo(endedAt);

        assertConflict(() -> row.end(NEXT, actor2, endedAt), PricingErrorCode.PRICE_END_CONFLICT,
                HttpStatus.CONFLICT);
        assertConflict(() -> row.end(NEXT.plusSeconds(1), actor2, endedAt), PricingErrorCode.PRICE_END_CONFLICT,
                HttpStatus.CONFLICT);
        assertConflict(() -> row.end(START, actor2, endedAt), PricingErrorCode.PRICE_INVALID,
                HttpStatus.BAD_REQUEST);
    }

    @Test
    void staleVersionIsAConflict() {
        var row = price(new BigDecimal("42.50"), START, null);
        row.requireVersion(0);
        assertConflict(() -> row.requireVersion(1), PricingErrorCode.PRICE_VERSION_CONFLICT, HttpStatus.CONFLICT);
    }

    private static void assertInvalid(ThrowingCallable call) {
        assertConflict(call, PricingErrorCode.PRICE_INVALID, HttpStatus.BAD_REQUEST);
    }

    private static void assertConflict(ThrowingCallable call, PricingErrorCode code, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(PricingException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(code);
            assertThat(ex.getStatus()).isEqualTo(status);
        });
    }
}
