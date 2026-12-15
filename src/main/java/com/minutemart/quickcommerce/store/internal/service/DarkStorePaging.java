package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

final class DarkStorePaging {
    private DarkStorePaging() {}

    static PageRequest request(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.STORE_PAGE_INVALID);
        }
        return PageRequest.of(page, size);
    }
}
