package com.minutemart.quickcommerce.promotion.api;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record OfferEvaluation(
        UUID skuId,
        BigDecimal base,
        BigDecimal discount,
        BigDecimal net,
        String currency,
        UUID promotionId,
        Long promotionVersion,
        DiscountType ruleType,
        BigDecimal ruleValue,
        BigDecimal ruleMaxDiscount,
        OfferOutcome reason) {
}
