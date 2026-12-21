package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.Reconciliation;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.store.api.StoreDemandApi;
import com.minutemart.quickcommerce.warehouse.api.WarehouseStockApi;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReconciliationScan {
    private final StoreDemandApi stores;
    private final WarehouseStockApi warehouses;
    private final ReconciliationService service;

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Kolkata")
    public void run() {
        scan(StockLocationType.WAREHOUSE);
        scan(StockLocationType.STORE);
    }

    private void scan(StockLocationType type) {
        UUID cursor = null;
        while (true) {
            var ids = type == StockLocationType.STORE ? stores.storesAfter(cursor) : warehouses.sitesAfter(cursor);
            for (var id : ids) {
                try {
                    service.scheduled(new StockSite(type, id));
                } catch (RuntimeException ex) {
                    log.error("Reconciliation failed for {} {}", type, id, ex);
                }
            }
            if (ids.size() < 100) {
                return;
            }
            cursor = ids.getLast();
        }
    }
}
