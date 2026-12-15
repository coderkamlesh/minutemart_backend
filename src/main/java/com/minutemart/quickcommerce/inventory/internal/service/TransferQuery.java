package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferChange;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferDetails;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPage;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferSummary;
import com.minutemart.quickcommerce.inventory.internal.dto.TransitPage;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferStatusHistoryRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDispatchItemRepository;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import com.minutemart.quickcommerce.warehouse.api.WarehouseTransferApi;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TransferQuery {
    private final StoreTransferApi stores;
    private final WarehouseTransferApi warehouses;
    private final StockTransferRepository transfers;
    private final StockTransferStatusHistoryRepository history;
    private final TransferLifecycle lifecycle;
    private final TransferLedger ledger;
    private final TransferDispatchItemRepository shipments;

    public TransitPage transit(StockLocationType type, UUID site, TransferActor actor, int page, int size) {
        authorize(type, site, actor);
        var result = shipments.transit(type == StockLocationType.WAREHOUSE, site, paging(page, size));
        return new TransitPage(result.getContent().stream().toList(), page, size, result.getTotalElements());
    }

    private static PageRequest paging(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new TransferException(TransferError.TRANSFER_PAGE_INVALID);
        }
        return PageRequest.of(page, size);
    }

    public TransferPage list(StockLocationType type, UUID site, TransferActor actor, TransferStatus status,
            int page, int size) {
        authorize(type, site, actor);
        var pageable = paging(page, size);
        var result = type == StockLocationType.WAREHOUSE ? transfers.outbound(site, status, pageable)
                : transfers.inbound(site, status, pageable);
        return new TransferPage(result.getContent().stream().map(TransferSummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public TransferDetails get(StockLocationType type, UUID site, UUID id, TransferActor actor) {
        return ledger.details(scoped(type, site, id, actor));
    }

    public List<TransferChange> history(StockLocationType type, UUID site, UUID id, TransferActor actor) {
        scoped(type, site, id, actor);
        return history.findByTransferIdOrderByTransferVersionDesc(id).stream().map(TransferChange::from).toList();
    }

    private StockTransfer scoped(StockLocationType type, UUID site, UUID id, TransferActor actor) {
        var transfer = lifecycle.lock(id);
        authorize(type, site, actor);
        boolean visible = switch (type) {
            case WAREHOUSE -> site.equals(transfer.getWarehouseId());
            case STORE -> site.equals(transfer.getStoreId()) && transfer.getDispatchedAt() != null;
        };
        if (!visible) {
            throw TransferLifecycle.missing();
        }
        return transfer;
    }

    private void authorize(StockLocationType type, UUID site, TransferActor actor) {
        switch (type) {
            case WAREHOUSE -> warehouses.requireDispatchRead(site, actor.accountId(), actor.roles());
            case STORE -> stores.requireReceivingRead(site, actor.accountId(), actor.roles());
        }
    }
}
