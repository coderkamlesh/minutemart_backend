package com.minutemart.quickcommerce.pricing.internal.service;

import com.minutemart.quickcommerce.pricing.internal.enums.PricingErrorCode;
import com.minutemart.quickcommerce.pricing.internal.exception.PricingException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

final class PricingPaging {
    private PricingPaging() {}

    static PageRequest request(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new PricingException(HttpStatus.BAD_REQUEST, PricingErrorCode.PRICE_PAGE_INVALID);
        }
        return PageRequest.of(page, size);
    }
}
