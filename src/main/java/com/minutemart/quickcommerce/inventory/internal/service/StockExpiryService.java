package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.entity.Stock;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StockExpiryService {
    private final StockRepository stocks;

    @Transactional
    public int blockExpired(int batchSize) {
        var rows = stocks.lockExpired(InventoryDates.today(), batchSize);
        rows.forEach(Stock::blockExpiredRemainder);
        return rows.size();
    }
}
