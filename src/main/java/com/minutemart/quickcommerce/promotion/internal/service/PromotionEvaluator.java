package com.minutemart.quickcommerce.promotion.internal.service;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.api.OfferEvaluation;
import com.minutemart.quickcommerce.promotion.api.OfferOutcome;
import com.minutemart.quickcommerce.promotion.api.PromotionLine;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

final class PromotionEvaluator {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private PromotionEvaluator() {}

    static OfferEvaluation evaluate(PromotionLine line, List<PromotionCandidate> candidates) {
        BigDecimal base = line.unitPrice().setScale(2).multiply(BigDecimal.valueOf(line.quantity())).setScale(2);
        PromotionCandidate winner = null;
        BigDecimal bestDiscount = ZERO;
        for (var candidate : candidates) {
            BigDecimal discount = discountFor(candidate, base, line.quantity());
            if (discount.signum() <= 0) {
                continue;
            }
            if (winner == null || discount.compareTo(bestDiscount) > 0
                    || (discount.compareTo(bestDiscount) == 0 && candidate.id().compareTo(winner.id()) < 0)) {
                winner = candidate;
                bestDiscount = discount;
            }
        }
        if (winner == null) {
            return OfferEvaluation.builder()
                    .skuId(line.skuId())
                    .base(base)
                    .discount(ZERO)
                    .net(base)
                    .currency("INR")
                    .reason(OfferOutcome.NO_ELIGIBLE_PROMOTION)
                    .build();
        }
        return OfferEvaluation.builder()
                .skuId(line.skuId())
                .base(base)
                .discount(bestDiscount)
                .net(base.subtract(bestDiscount).setScale(2))
                .currency("INR")
                .promotionId(winner.id())
                .promotionVersion(winner.version())
                .ruleType(winner.discountType())
                .ruleValue(winner.discountValue())
                .ruleMaxDiscount(winner.maxDiscount())
                .reason(OfferOutcome.APPLIED)
                .build();
    }

    private static BigDecimal discountFor(PromotionCandidate candidate, BigDecimal base, int quantity) {
        BigDecimal discount;
        if (candidate.discountType() == DiscountType.FLAT) {
            discount = candidate.discountValue().multiply(BigDecimal.valueOf(quantity));
        } else {
            discount = base.multiply(candidate.discountValue()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
            if (candidate.maxDiscount() != null) {
                discount = discount.min(candidate.maxDiscount());
            }
        }
        return discount.min(base).setScale(2);
    }
}
