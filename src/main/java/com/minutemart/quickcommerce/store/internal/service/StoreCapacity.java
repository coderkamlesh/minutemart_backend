package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.StoreCapacityQueries;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreCapacity {
    private final StoreCapacityQueries storeCapacityQueries;

    // Called under the store lock, before mutating the managed bin.
    void requireSpace(UUID storeId, BigDecimal limit, BigDecimal delta) {
        var allocated = storeCapacityQueries.allocatedCapacity(storeId).orElse(BigDecimal.ZERO);
        if (allocated.add(delta).compareTo(limit) > 0) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STORE_CAPACITY_EXCEEDED);
        }
    }
}
