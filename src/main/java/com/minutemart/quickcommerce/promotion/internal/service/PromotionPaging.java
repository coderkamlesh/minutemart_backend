package com.minutemart.quickcommerce.promotion.internal.service;

import com.minutemart.quickcommerce.promotion.internal.enums.PromotionErrorCode;
import com.minutemart.quickcommerce.promotion.internal.exception.PromotionException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

final class PromotionPaging {
    private PromotionPaging() {}

    static PageRequest request(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new PromotionException(HttpStatus.BAD_REQUEST, PromotionErrorCode.PROMOTION_PAGE_INVALID);
        }
        return PageRequest.of(page, size);
    }
}
