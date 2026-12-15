package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferAllocation;
import com.minutemart.quickcommerce.inventory.internal.enums.AllocationStatus;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferAllocationRepository;
import com.minutemart.quickcommerce.warehouse.api.WarehouseEligibilityApi;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class TransferExpiry {
    private final TransferLifecycle lifecycle;
    private final TransferLedger ledger;
    private final StockTransferAllocationRepository allocations;
    private final StockRepository stocks;
    private final WarehouseEligibilityApi warehouses;

    @Transactional
    public void release(UUID transferId) {
        var transfer = lifecycle.lock(transferId);
        // Serialize with other postings even if the source has since been deactivated.
        warehouses.isActive(transfer.getWarehouseId());
        var held = allocations.forTransfer(transferId).stream()
                .filter(row -> row.getStatus() == AllocationStatus.RESERVED).toList();
        var lots = ledger.lots(held.stream().map(StockTransferAllocation::getStockId).collect(Collectors.toSet()));
        var today = InventoryDates.today();
        boolean changed = false;
        for (var row : held) {
            if (InventoryDates.expired(lots.get(row.getStockId()).expiryDate(), today)) {
                stocks.lockById(row.getStockId()).releaseTransfer(row.getQuantity(), true);
                row.release();
                changed = true;
            }
        }
        if (changed) {
            lifecycle.record(transfer, TransferAction.EXPIRED, transferId, null);
        }
    }
}
