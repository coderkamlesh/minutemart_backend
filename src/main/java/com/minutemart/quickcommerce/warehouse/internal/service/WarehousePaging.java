package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

final class WarehousePaging {
    private WarehousePaging() {}

    static PageRequest request(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.WAREHOUSE_PAGE_INVALID);
        }
        return PageRequest.of(page, size);
    }
}
