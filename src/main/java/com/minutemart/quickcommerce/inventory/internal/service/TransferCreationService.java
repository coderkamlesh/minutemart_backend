package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferDetails;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferItem;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferStatusHistory;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferItemRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferStatusHistoryRepository;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import com.minutemart.quickcommerce.store.events.ReplenishmentRequestApprovedEvent;
import com.minutemart.quickcommerce.warehouse.api.WarehouseEligibilityApi;
import com.minutemart.quickcommerce.warehouse.api.WarehouseManagerAccessApi;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TransferCreationService {
    private final StockTransferRepository transfers;
    private final StockTransferItemRepository items;
    private final StockTransferStatusHistoryRepository history;
    private final StockLocations locations;
    private final StoreTransferApi stores;
    private final WarehouseEligibilityApi warehouses;
    private final WarehouseManagerAccessApi managers;
    private final TransferAllocator allocator;
    private final TransferLifecycle lifecycle;
    private final TransferLedger ledger;

    public void receive(ReplenishmentRequestApprovedEvent approval) {
        if (replayed(approval)) {
            return;
        }
        var skus = approval.lines().stream().map(ReplenishmentRequestApprovedEvent.Line::skuId).collect(Collectors.toSet());
        // Serialize first delivery by destination and recheck after waiting. Database uniqueness is the final guard.
        var eligible = stores.eligibleStorage(approval.storeId(), skus);
        if (replayed(approval)) {
            return;
        }
        boolean active = warehouses.isActive(approval.warehouseId());
        var source = locations.resolve(StockLocationType.WAREHOUSE, approval.warehouseId());
        var destination = locations.resolve(StockLocationType.STORE, approval.storeId());
        var transfer = transfers.saveAndFlush(new StockTransfer(approval, source, destination));
        var demand = approval.lines().stream()
                .map(line -> items.save(new StockTransferItem(transfer.getId(), line))).toList();
        history.save(new StockTransferStatusHistory(transfer, null, TransferAction.CREATED,
                approval.requestId(), approval.reviewedBy()));
        if (active && allocator.allocate(transfer, demand, eligible)) {
            lifecycle.record(transfer, TransferAction.ALLOCATED, transfer.getId(), approval.reviewedBy());
        }
    }

    public TransferDetails retry(UUID warehouseId, UUID id, long version, TransferActor actor) {
        var transfer = lifecycle.lock(id);
        if (!warehouseId.equals(transfer.getWarehouseId())) {
            throw TransferLifecycle.missing();
        }
        var demand = items.findByTransferIdOrderByLineNumberAsc(id);
        var eligible = stores.eligibleStorage(transfer.getStoreId(),
                demand.stream().map(StockTransferItem::getSkuId).collect(Collectors.toSet()));
        managers.requireManager(warehouseId, actor.accountId(), actor.roles());
        transfer.requireVersion(version);
        if (allocator.allocate(transfer, demand, eligible)) {
            lifecycle.record(transfer, TransferAction.ALLOCATED, id, actor.accountId());
        }
        return ledger.details(transfer);
    }

    private boolean replayed(ReplenishmentRequestApprovedEvent approval) {
        var prior = transfers.findByReplenishmentRequestId(approval.requestId());
        if (prior.isEmpty()) {
            return false;
        }
        var saved = prior.get();
        var lines = items.findByTransferIdOrderByLineNumberAsc(saved.getId()).stream()
                .map(StockTransferItem::authorization).toList();
        var original = ReplenishmentRequestApprovedEvent.builder()
                .requestId(saved.getReplenishmentRequestId()).requestNumber(saved.getRequestNumber())
                .requestVersion(saved.getRequestVersion()).warehouseId(saved.getWarehouseId())
                .storeId(saved.getStoreId()).priority(saved.getPriority()).reviewedBy(saved.getApprovedBy())
                .reviewedAt(saved.getApprovedAt()).lines(lines).build();
        if (!original.equals(approval)) {
            throw new IllegalStateException("Conflicting replenishment approval " + approval.requestId());
        }
        return true;
    }
}
