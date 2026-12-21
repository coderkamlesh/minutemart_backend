package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.FefoCandidate;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferLot;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferAllocation;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferItem;
import com.minutemart.quickcommerce.inventory.internal.enums.AllocationStatus;
import com.minutemart.quickcommerce.inventory.internal.repository.StockQueries;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferAllocationRepository;
import com.minutemart.quickcommerce.warehouse.api.WarehouseTransferApi;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class TransferAllocator {
    private final StockTransferAllocationRepository allocations;
    private final StockRepository stocks;
    private final StockQueries stockQueries;
    private final WarehouseTransferApi warehouse;
    private final TransferLedger ledger;

    // The source warehouse is locked before any stock rows. Keep prior valid claims on a retry.
    boolean allocate(StockTransfer transfer, List<StockTransferItem> items, Map<UUID, String> eligible) {
        var saved = allocations.forTransfer(transfer.getId());
        var held = saved.stream().filter(a -> a.getStatus() == AllocationStatus.RESERVED).toList();
        var lots = ledger.lots(held.stream().map(StockTransferAllocation::getStockId).collect(Collectors.toSet()));
        var bins = warehouse.activeBins(transfer.getWarehouseId(),
                lots.values().stream().map(TransferLot::binId).collect(Collectors.toSet()));
        var demand = items.stream().collect(Collectors.toMap(StockTransferItem::getId, Function.identity()));
        var today = InventoryDates.today();
        boolean changed = false;
        for (var claim : held) {
            var lot = lots.get(claim.getStockId());
            var item = demand.get(claim.getTransferItemId());
            boolean expired = InventoryDates.expired(lot.expiryDate(), today);
            if (expired || !item.getStorageType().equals(bins.get(lot.binId()))
                    || !item.getStorageType().equals(eligible.get(item.getSkuId()))) {
                stocks.lockById(claim.getStockId()).releaseTransfer(claim.getQuantity(), expired);
                claim.release();
                changed = true;
            }
        }
        if (changed) {
            // FEFO reads must see released packs during a retry.
            stocks.flush();
        }
        var assigned = new HashMap<UUID, Long>();
        for (var row : saved) {
            if (row.getStatus() != AllocationStatus.RELEASED) {
                assigned.merge(row.getTransferItemId(), row.getQuantity(), Math::addExact);
            }
        }
        for (var line : items) {
            long needed = line.getApprovedQuantity() - assigned.getOrDefault(line.getId(), 0L);
            if (needed > 0 && line.getStorageType().equals(eligible.get(line.getSkuId()))) {
                changed |= reserve(transfer, line, needed, today);
            }
        }
        return changed;
    }

    private boolean reserve(StockTransfer transfer, StockTransferItem line, long needed, LocalDate today) {
        var candidates = stockQueries.fefo(transfer.getSourceLocationId(), line.getSkuId(), today);
        var bins = warehouse.activeBins(transfer.getWarehouseId(),
                candidates.stream().map(FefoCandidate::binId).collect(Collectors.toSet()));
        long remaining = needed;
        for (var row : candidates) {
            if (!line.getStorageType().equals(bins.get(row.binId()))) {
                continue;
            }
            var stock = stocks.lockById(row.stockId());
            long take = Math.min(remaining, stock.freePacks());
            if (take <= 0 || InventoryDates.expired(row.expiryDate(), InventoryDates.today())) {
                continue;
            }
            stock.reserveForTransfer(take);
            allocations.save(new StockTransferAllocation(line.getId(), stock.getId(), take));
            remaining -= take;
            if (remaining == 0) {
                break;
            }
        }
        return remaining < needed;
    }
}
