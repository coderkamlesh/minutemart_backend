package com.minutemart.quickcommerce.promotion.internal.service;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.internal.entity.Promotion;
import java.math.BigDecimal;
import java.util.UUID;

record PromotionCandidate(UUID id, long version, DiscountType discountType, BigDecimal discountValue,
        BigDecimal maxDiscount) {

    static PromotionCandidate from(Promotion promotion) {
        return new PromotionCandidate(promotion.getId(), promotion.getVersion(), promotion.getDiscountType(),
                promotion.getDiscountValue(), promotion.getMaxDiscount());
    }
}
