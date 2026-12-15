package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.AllocationView;
import com.minutemart.quickcommerce.inventory.internal.dto.DiscrepancyView;
import com.minutemart.quickcommerce.inventory.internal.dto.DispatchView;
import com.minutemart.quickcommerce.inventory.internal.dto.ReceiptLine;
import com.minutemart.quickcommerce.inventory.internal.dto.ReceiptView;
import com.minutemart.quickcommerce.inventory.internal.dto.ShipmentLine;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferDemand;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferDetails;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferLot;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferProgress;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferSummary;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferAllocation;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferItem;
import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatchItem;
import com.minutemart.quickcommerce.inventory.internal.enums.AllocationStatus;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import com.minutemart.quickcommerce.inventory.internal.repository.StockQueries;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferAllocationRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferItemRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDiscrepancyRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDispatchItemRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferDispatchRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferReceiptItemRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferReceiptRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class TransferLedger {
    private final StockTransferItemRepository items;
    private final StockTransferAllocationRepository allocations;
    private final TransferDispatchRepository dispatches;
    private final TransferDispatchItemRepository shipments;
    private final TransferReceiptRepository receipts;
    private final TransferReceiptItemRepository receiptItems;
    private final TransferDiscrepancyRepository discrepancies;
    private final StockQueries stockQueries;

    // The caller holds the transfer lock. Read each collection once, without a Cartesian join.
    TransferDetails details(StockTransfer transfer) {
        var id = transfer.getId();
        var demands = items.findByTransferIdOrderByLineNumberAsc(id);
        var assigned = allocations.forTransfer(id);
        var shipped = shipments.forTransfer(id);
        var stockIds = assigned.stream().map(StockTransferAllocation::getStockId).collect(Collectors.toSet());
        var lots = lots(stockIds);
        return TransferDetails.builder()
                .transfer(TransferSummary.from(transfer))
                .items(progress(demands, assigned, shipped))
                .allocations(assigned.stream().map(a -> AllocationView.from(a, lots.get(a.getStockId()))).toList())
                .dispatches(dispatches.findByTransferIdOrderByDispatchedAtAsc(id).stream().map(DispatchView::from).toList())
                .shipments(shipped.stream().map(ShipmentLine::from).toList())
                .receipts(receipts.forTransfer(id).stream().map(ReceiptView::from).toList())
                .receiptLines(receiptItems.forTransfer(id).stream().map(ReceiptLine::from).toList())
                .discrepancies(discrepancies.forTransfer(id).stream().map(DiscrepancyView::from).toList())
                .build();
    }

    TransferStatus currentStatus(UUID id) {
        var balances = progress(items.findByTransferIdOrderByLineNumberAsc(id),
                allocations.forTransfer(id), shipments.forTransfer(id));
        var issues = discrepancies.forTransfer(id).stream().map(DiscrepancyView::from).toList();
        return TransferState.status(balances, issues);
    }

    Map<UUID, TransferLot> lots(Set<UUID> stockIds) {
        if (stockIds.isEmpty()) {
            return Map.of();
        }
        return stockQueries.transferLots(stockIds).stream().collect(Collectors.toMap(TransferLot::stockId, Function.identity()));
    }

    static List<TransferProgress> progress(List<StockTransferItem> items, List<StockTransferAllocation> allocations,
            List<TransferDispatchItem> shipments) {
        var byItem = allocations.stream().collect(Collectors.groupingBy(StockTransferAllocation::getTransferItemId));
        var byAllocation = shipments.stream().collect(Collectors.toMap(TransferDispatchItem::getAllocationId, Function.identity()));
        var result = new ArrayList<TransferProgress>();
        for (var item : items) {
            long reserved = 0, sent = 0, received = 0, damaged = 0, shortPacks = 0;
            for (var allocation : byItem.getOrDefault(item.getId(), List.of())) {
                if (allocation.getStatus() == AllocationStatus.RESERVED) {
                    reserved = Math.addExact(reserved, allocation.getQuantity());
                } else if (allocation.getStatus() == AllocationStatus.DISPATCHED) {
                    var line = byAllocation.get(allocation.getId());
                    sent = Math.addExact(sent, line.getQuantity());
                    received = Math.addExact(received, line.getReceivedQuantity());
                    damaged = Math.addExact(damaged, line.getDamagedQuantity());
                    shortPacks = Math.addExact(shortPacks, line.getShortageQuantity());
                }
            }
            long pending = item.getApprovedQuantity() - sent - reserved;
            if (pending < 0) {
                throw new IllegalStateException("Allocation exceeds approval: " + item.getId());
            }
            result.add(TransferProgress.builder().demand(TransferDemand.from(item)).pending(pending)
                    .reserved(reserved).dispatched(sent).inTransit(sent - received - shortPacks)
                    .accepted(received - damaged).damaged(damaged).shortage(shortPacks).build());
        }
        return List.copyOf(result);
    }
}
