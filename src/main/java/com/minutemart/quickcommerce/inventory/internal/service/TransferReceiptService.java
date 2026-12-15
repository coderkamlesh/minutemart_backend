package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.ResolveDiscrepancy;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferDetails;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPosting;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferReceiptRequest;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferAllocation;
import com.minutemart.quickcommerce.inventory.internal.entity.TransferDiscrepancy;
import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatchItem;
import com.minutemart.quickcommerce.inventory.internal.entity.TransferReceipt;
import com.minutemart.quickcommerce.inventory.internal.entity.TransferReceiptItem;
import com.minutemart.quickcommerce.inventory.internal.enums.DiscrepancyType;
import com.minutemart.quickcommerce.inventory.internal.enums.Resolution;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferAllocationRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDiscrepancyRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDispatchItemRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDispatchRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferReceiptItemRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferReceiptRepository;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import java.util.HashSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TransferReceiptService {
    private final TransferLifecycle lifecycle;
    private final StoreTransferApi stores;
    private final TransferLedger ledger;
    private final TransferDispatchRepository dispatches;
    private final TransferDispatchItemRepository shipments;
    private final StockTransferAllocationRepository allocations;
    private final TransferReceiptRepository receipts;
    private final TransferReceiptItemRepository items;
    private final TransferDiscrepancyRepository discrepancies;

    public TransferPosting receive(UUID storeId, UUID transferId, UUID dispatchId,
            TransferActor actor, long version, TransferReceiptRequest input) {
        var transfer = lockDestination(storeId, transferId);
        stores.requireReceiver(storeId, actor.accountId(), actor.roles());
        dispatches.findById(dispatchId).filter(dispatch -> dispatch.getTransferId().equals(transferId))
                .orElseThrow(TransferLifecycle::missing);
        var hash = TransferRequestHash.receipt(input);
        var prior = receipts.findByDispatchIdAndIdempotencyKey(dispatchId, input.idempotencyKey());
        if (prior.isPresent()) {
            if (!prior.get().getRequestHash().equals(hash)) {
                throw new TransferException(TransferError.TRANSFER_CONFLICT);
            }
            return new TransferPosting(prior.get().getId(), false, ledger.details(transfer));
        }
        transfer.requireVersion(version);
        var shipped = shipments.forTransfer(transferId).stream().filter(line -> dispatchId.equals(line.getDispatchId()))
                .collect(Collectors.toMap(TransferDispatchItem::getId, Function.identity()));
        var stockIds = allocations.forTransfer(transferId).stream()
                .collect(Collectors.toMap(StockTransferAllocation::getId, StockTransferAllocation::getStockId));
        var lots = ledger.lots(new HashSet<>(stockIds.values()));
        var receipt = receipts.save(new TransferReceipt(dispatchId, input.idempotencyKey(), hash, actor.accountId()));
        for (var decision : input.lines()) {
            var shipment = shipped.remove(decision.dispatchItemId());
            if (shipment == null) {
                throw new TransferException(TransferError.TRANSFER_INVALID_LINES);
            }
            var lot = lots.get(stockIds.get(shipment.getAllocationId()));
            if (decision.acceptedQuantity() > 0 && InventoryDates.expired(lot.expiryDate(), InventoryDates.today())) {
                throw new TransferException(TransferError.TRANSFER_EXPIRED);
            }
            record(receipt, shipment, decision);
        }
        lifecycle.record(transfer, TransferAction.RECEIVED, receipt.getId(), actor.accountId());
        return new TransferPosting(receipt.getId(), true, ledger.details(transfer));
    }

    private void record(TransferReceipt receipt, TransferDispatchItem shipment, TransferReceiptRequest.Line line) {
        shipment.account(line.acceptedQuantity(), line.damagedQuantity(), line.shortageQuantity());
        var saved = items.save(new TransferReceiptItem(receipt.getId(), shipment.getId(), line.acceptedQuantity(),
                line.damagedQuantity(), line.shortageQuantity(), line.reason()));
        if (line.damagedQuantity() > 0) {
            discrepancies.save(new TransferDiscrepancy(saved.getId(), DiscrepancyType.DAMAGED, line.damagedQuantity()));
        }
        if (line.shortageQuantity() > 0) {
            discrepancies.save(new TransferDiscrepancy(saved.getId(), DiscrepancyType.SHORTAGE, line.shortageQuantity()));
        }
    }

    public TransferDetails resolve(UUID storeId, UUID transferId, UUID discrepancyId,
            TransferActor actor, long version, ResolveDiscrepancy input) {
        var transfer = lockDestination(storeId, transferId);
        stores.requireManager(storeId, actor.accountId(), actor.roles());
        transfer.requireVersion(version);
        var issue = discrepancies.forTransfer(transferId).stream().filter(row -> discrepancyId.equals(row.getId()))
                .findFirst().orElseThrow(TransferLifecycle::missing);
        issue.resolve(input.resolution(), input.reason(), actor.accountId());
        if (input.resolution() == Resolution.REOPEN_TRANSIT) {
            var item = items.findById(issue.getReceiptItemId()).orElseThrow(TransferLifecycle::missing);
            var shipment = shipments.findById(item.getDispatchItemId()).orElseThrow(TransferLifecycle::missing);
            shipment.reopen(issue.getQuantity());
        }
        lifecycle.record(transfer, TransferAction.RESOLVED, discrepancyId, actor.accountId());
        return ledger.details(transfer);
    }

    private StockTransfer lockDestination(UUID storeId, UUID transferId) {
        var transfer = lifecycle.lock(transferId);
        if (!storeId.equals(transfer.getStoreId()) || transfer.getDispatchedAt() == null) {
            throw TransferLifecycle.missing();
        }
        return transfer;
    }
}
