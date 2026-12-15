package com.minutemart.quickcommerce.serviceability.internal.service;

import com.minutemart.quickcommerce.serviceability.internal.enums.ServiceabilityErrorCode;
import com.minutemart.quickcommerce.serviceability.internal.exception.ServiceabilityException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

final class CoveragePaging {
    private CoveragePaging() {}

    static PageRequest request(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ServiceabilityException(HttpStatus.BAD_REQUEST,
                    ServiceabilityErrorCode.COVERAGE_PAGE_INVALID);
        }
        return PageRequest.of(page, size);
    }
}
