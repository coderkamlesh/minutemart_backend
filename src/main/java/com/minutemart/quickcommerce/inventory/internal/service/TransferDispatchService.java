package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.DispatchRequest;
import com.minutemart.quickcommerce.inventory.internal.dto.DispatchVolume;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferDispatchedEvent;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferLot;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPosting;
import com.minutemart.quickcommerce.inventory.internal.entity.StockMovement;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferAllocation;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferItem;
import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatch;
import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatchItem;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementType;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.DispatchQueries;
import com.minutemart.quickcommerce.inventory.internal.repository.StockMovementRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferAllocationRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferItemRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDispatchItemRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDispatchRepository;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import com.minutemart.quickcommerce.warehouse.api.WarehouseTransferApi;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TransferDispatchService {
    private final TransferLifecycle lifecycle;
    private final StoreTransferApi stores;
    private final WarehouseTransferApi warehouses;
    private final StockTransferItemRepository items;
    private final StockTransferAllocationRepository allocations;
    private final TransferDispatchRepository dispatches;
    private final TransferDispatchItemRepository shipments;
    private final DispatchQueries dispatchQueries;
    private final StockRepository stocks;
    private final StockMovementRepository movements;
    private final TransferLedger ledger;
    private final ApplicationEventPublisher events;

    public TransferPosting dispatch(UUID warehouseId, UUID id, TransferActor actor, long version, DispatchRequest input) {
        var transfer = lifecycle.lock(id);
        if (!transfer.getWarehouseId().equals(warehouseId)) {
            throw TransferLifecycle.missing();
        }
        var hash = TransferRequestHash.dispatch(input);
        var prior = dispatches.findByTransferIdAndIdempotencyKey(id, input.idempotencyKey());
        if (prior.isPresent()) {
            warehouses.requireDispatcher(warehouseId, actor.accountId(), actor.roles());
            if (!prior.get().getRequestHash().equals(hash)) {
                throw new TransferException(TransferError.TRANSFER_CONFLICT);
            }
            return new TransferPosting(prior.get().getId(), false, ledger.details(transfer));
        }
        var demand = items.findByTransferIdOrderByLineNumberAsc(id).stream()
                .collect(Collectors.toMap(StockTransferItem::getId, Function.identity()));
        var eligible = stores.eligibleStorage(transfer.getStoreId(),
                demand.values().stream().map(StockTransferItem::getSkuId).collect(Collectors.toSet()));
        warehouses.requireDispatcher(warehouseId, actor.accountId(), actor.roles());
        transfer.requireVersion(version);
        var selected = select(id, input.allocationIds());
        var lots = ledger.lots(selected.stream().map(StockTransferAllocation::getStockId).collect(Collectors.toSet()));
        var bins = warehouses.activeBins(warehouseId, lots.values().stream().map(TransferLot::binId).collect(Collectors.toSet()));
        var dispatch = dispatches.save(new TransferDispatch(id, input.idempotencyKey(), hash, actor.accountId()));
        for (var allocation : selected) {
            var item = demand.get(allocation.getTransferItemId());
            var lot = lots.get(allocation.getStockId());
            if (!item.getStorageType().equals(eligible.get(item.getSkuId()))
                    || !item.getStorageType().equals(bins.get(lot.binId()))) {
                throw new TransferException(TransferError.TRANSFER_UNAVAILABLE);
            }
            post(dispatch, allocation, lot);
        }
        lifecycle.record(transfer, TransferAction.DISPATCHED, dispatch.getId(), actor.accountId());
        // lifecycle.record flushes the dispatch lines before this JDBC aggregate.
        var totals = dispatchQueries.dispatchedVolumes(bins.keySet()).stream()
                .collect(Collectors.toMap(DispatchVolume::binId, DispatchVolume::total));
        events.publishEvent(new TransferDispatchedEvent(warehouseId, dispatch.getId(), actor.accountId(), totals));
        return new TransferPosting(dispatch.getId(), true, ledger.details(transfer));
    }

    private List<StockTransferAllocation> select(UUID id, List<UUID> ids) {
        var distinct = new HashSet<>(ids);
        var selected = allocations.forTransfer(id).stream().filter(row -> distinct.contains(row.getId())).toList();
        if (distinct.size() != ids.size() || selected.size() != ids.size()) {
            throw new TransferException(TransferError.TRANSFER_INVALID_LINES);
        }
        return selected;
    }

    private void post(TransferDispatch dispatch, StockTransferAllocation allocation, TransferLot lot) {
        var stock = stocks.lockById(allocation.getStockId());
        if (InventoryDates.expired(lot.expiryDate(), InventoryDates.today())) {
            throw new TransferException(TransferError.TRANSFER_UNAVAILABLE);
        }
        allocation.dispatch();
        stock.dispatchReserved(allocation.getQuantity());
        var line = shipments.save(new TransferDispatchItem(dispatch.getId(), allocation, lot.binId(), lot.packVolumeM3()));
        movements.save(new StockMovement(stock.getId(), MovementType.TRANSFER_OUT, line.getId(),
                line.getQuantity(), dispatch.getDispatchedBy(), dispatch.getDispatchedAt()));
    }
}
