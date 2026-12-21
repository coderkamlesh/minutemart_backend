package com.minutemart.quickcommerce.promotion.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.api.OfferEvaluation;
import com.minutemart.quickcommerce.promotion.api.OfferOutcome;
import com.minutemart.quickcommerce.promotion.api.PromotionLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PromotionEvaluatorTest {
    private static final UUID SKU = UUID.fromString("00000000-0000-0000-0000-0000000000aa");

    @Test
    void bestSingleOfferWinsPerLine() {
        var percent = candidate("00000000-0000-0000-0000-000000000002", DiscountType.PERCENTAGE, "10.00", null);
        var flat = candidate("00000000-0000-0000-0000-000000000001", DiscountType.FLAT, "4.00", null);

        OfferEvaluation result = PromotionEvaluator.evaluate(line("50.00", 2), List.of(flat, percent));

        assertThat(result.skuId()).isEqualTo(SKU);
        assertThat(result.reason()).isEqualTo(OfferOutcome.APPLIED);
        assertThat(result.currency()).isEqualTo("INR");
        assertThat(result.base()).isEqualByComparingTo("100.00");
        assertThat(result.discount()).isEqualByComparingTo("10.00");
        assertThat(result.net()).isEqualByComparingTo("90.00");
        assertThat(result.promotionId()).isEqualTo(percent.id());
        assertThat(result.promotionVersion()).isEqualTo(3L);
        assertThat(result.ruleType()).isEqualTo(DiscountType.PERCENTAGE);
        assertThat(result.ruleValue()).isEqualByComparingTo("10.00");
        assertThat(result.ruleMaxDiscount()).isNull();
    }

    @Test
    void tieBreaksByLowestPromotionIdRegardlessOfOrder() {
        var low = candidate("00000000-0000-0000-0000-000000000001", DiscountType.FLAT, "4.00", null);
        var high = candidate("00000000-0000-0000-0000-000000000002", DiscountType.FLAT, "4.00", null);
        List<List<PromotionCandidate>> orders = List.of(List.of(low, high), List.of(high, low));

        for (var candidates : orders) {
            OfferEvaluation result = PromotionEvaluator.evaluate(line("50.00", 1), candidates);
            assertThat(result.promotionId()).isEqualTo(low.id());
            assertThat(result.discount()).isEqualByComparingTo("4.00");
            assertThat(result.net()).isEqualByComparingTo("46.00");
        }
    }

    @Test
    void percentageRoundsOncePerLineAndAppliesCap() {
        var rounded = PromotionEvaluator.evaluate(line("0.35", 3),
                List.of(candidate("00000000-0000-0000-0000-000000000001", DiscountType.PERCENTAGE, "10.00", null)));
        assertThat(rounded.base()).isEqualByComparingTo("1.05");
        assertThat(rounded.discount()).isEqualByComparingTo("0.11");
        assertThat(rounded.net()).isEqualByComparingTo("0.94");

        var halfUp = PromotionEvaluator.evaluate(line("33.33", 1),
                List.of(candidate("00000000-0000-0000-0000-000000000001", DiscountType.PERCENTAGE, "15.00", null)));
        assertThat(halfUp.discount()).isEqualByComparingTo("5.00");
        assertThat(halfUp.net()).isEqualByComparingTo("28.33");

        var capped = PromotionEvaluator.evaluate(line("50.00", 2),
                List.of(candidate("00000000-0000-0000-0000-000000000001", DiscountType.PERCENTAGE, "10.00", "5.00")));
        assertThat(capped.discount()).isEqualByComparingTo("5.00");
        assertThat(capped.net()).isEqualByComparingTo("95.00");
        assertThat(capped.ruleMaxDiscount()).isEqualByComparingTo("5.00");
    }

    @Test
    void discountIsClampedToBaseAndZeroPayableIsAllowed() {
        OfferEvaluation flat = PromotionEvaluator.evaluate(line("50.00", 2),
                List.of(candidate("00000000-0000-0000-0000-000000000001", DiscountType.FLAT, "60.00", null)));
        assertThat(flat.base()).isEqualByComparingTo("100.00");
        assertThat(flat.discount()).isEqualByComparingTo("100.00");
        assertThat(flat.net()).isEqualByComparingTo("0.00");
        assertThat(flat.net().scale()).isEqualTo(2);

        OfferEvaluation single = PromotionEvaluator.evaluate(line("50.00", 1),
                List.of(candidate("00000000-0000-0000-0000-000000000001", DiscountType.PERCENTAGE, "100.00", null)));
        assertThat(single.discount()).isEqualByComparingTo("50.00");
        assertThat(single.net()).isEqualByComparingTo("0.00");
    }

    @Test
    void nonPositiveRoundedDiscountAndNoCandidatesYieldNoEligiblePromotion() {
        List<PromotionCandidate> tiny = List.of(
                candidate("00000000-0000-0000-0000-000000000001", DiscountType.PERCENTAGE, "1.00", null));
        for (var candidates : List.of(tiny, List.<PromotionCandidate>of())) {
            OfferEvaluation result = PromotionEvaluator.evaluate(line("0.01", 1), candidates);
            assertThat(result.reason()).isEqualTo(OfferOutcome.NO_ELIGIBLE_PROMOTION);
            assertThat(result.base()).isEqualByComparingTo("0.01");
            assertThat(result.discount()).isEqualByComparingTo("0.00");
            assertThat(result.net()).isEqualByComparingTo("0.01");
            assertThat(result.net().scale()).isEqualTo(2);
            assertThat(result.promotionId()).isNull();
            assertThat(result.promotionVersion()).isNull();
            assertThat(result.ruleType()).isNull();
            assertThat(result.ruleValue()).isNull();
            assertThat(result.ruleMaxDiscount()).isNull();
        }
    }

    private static PromotionCandidate candidate(String id, DiscountType type, String value, String cap) {
        return new PromotionCandidate(UUID.fromString(id), 3L, type, new BigDecimal(value),
                cap == null ? null : new BigDecimal(cap));
    }

    private static PromotionLine line(String unitPrice, int quantity) {
        return new PromotionLine(SKU, new BigDecimal(unitPrice), "INR", quantity);
    }
}
