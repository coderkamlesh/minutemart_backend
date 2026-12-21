package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateGoodsReceiptRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptLine;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptSummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceipt;
import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceiptItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderStatusHistory;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderStatusHistoryRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GoodsReceiptService {
    private final WarehouseStaffAccess access;
    private final PurchaseOrderQuery purchases;
    private final PurchaseOrderItemRepository orderItems;
    private final PurchaseOrderStatusHistoryRepository history;
    private final GoodsReceiptRepository receipts;
    private final GoodsReceiptItemRepository items;

    public record ReceiptResult(GoodsReceiptDetails details, boolean created) {}

    private record Batch(UUID itemId, String number) {}

    @Transactional
    public ReceiptResult receive(UUID warehouseId, ReceivingActor actor, CreateGoodsReceiptRequest request) {
        // The assignment guard holds the same warehouse lock as PO changes through commit.
        access.requireReceiver(warehouseId, actor);
        var hash = ReceiptRequestHash.of(request);
        var replay = receipts.findByWarehouseIdAndIdempotencyKey(warehouseId, request.idempotencyKey());
        if (replay.isPresent()) {
            var saved = replay.get();
            saved.requireMatchingRequest(hash);
            return result(saved, items.findByGoodsReceiptIdOrderByLineNumberAsc(saved.getId()), false);
        }

        var order = purchases.find(warehouseId, request.purchaseOrderId());
        var previous = order.getStatus();
        var receipt = new GoodsReceipt(warehouseId, order.getId(), actor.accountId(), request.idempotencyKey(), hash);
        order.recordReceipt(actor.accountId(), receipt.getReceivedAt());
        receipts.saveAndFlush(receipt);
        var lines = receiveLines(receipt, request.lines());
        if (previous != order.getStatus()) {
            history.save(new PurchaseOrderStatusHistory(order, previous, receipt.getGrnNumber()));
        }
        return result(receipt, lines, true);
    }

    private List<GoodsReceiptItem> receiveLines(GoodsReceipt receipt, List<CreateGoodsReceiptRequest.Line> lines) {
        var byId = orderItems.findByPurchaseOrderIdOrderByLineNumberAsc(receipt.getPurchaseOrderId()).stream()
                .collect(Collectors.toMap(PurchaseOrderItem::getId, Function.identity()));
        var batches = new HashSet<Batch>();
        var result = new ArrayList<GoodsReceiptItem>(lines.size());
        for (var line : lines) {
            var item = byId.get(line.purchaseOrderItemId());
            if (item == null) {
                throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.RECEIPT_LINE_INVALID);
            }
            if (!batches.add(new Batch(item.getId(), line.batchNumber()))) {
                throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.RECEIPT_BATCH_DUPLICATE);
            }
            item.receive(line.receivedQuantity());
            result.add(items.save(new GoodsReceiptItem(receipt, result.size() + 1, item, line)));
        }
        return result;
    }

    private static ReceiptResult result(GoodsReceipt receipt, List<GoodsReceiptItem> lines, boolean created) {
        var details = new GoodsReceiptDetails(GoodsReceiptSummary.from(receipt),
                lines.stream().map(GoodsReceiptLine::from).toList());
        return new ReceiptResult(details, created);
    }
}
