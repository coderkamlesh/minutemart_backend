package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateSupplierReturnRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnSummary;
import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceiptItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturn;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnStatusHistory;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnAction;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnStatusHistoryRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SupplierReturnService {
    private final WarehouseStaffAccess access;
    private final SupplierReturnQuery query;
    private final PurchaseOrderQuery purchases;
    private final GoodsReceiptRepository receipts;
    private final GoodsReceiptItemRepository batches;
    private final SupplierReturnRepository returns;
    private final SupplierReturnItemRepository items;
    private final SupplierReturnStatusHistoryRepository history;

    public record Creation(SupplierReturnDetails details, boolean created) {}

    public Creation create(UUID warehouseId, ReceivingActor actor, CreateSupplierReturnRequest request) {
        access.requireManager(warehouseId, actor);
        var hash = SupplierReturnHash.of(request);
        var replay = returns.findByWarehouseIdAndIdempotencyKey(warehouseId, request.idempotencyKey());
        if (replay.isPresent()) {
            replay.get().requireSameRequest(hash);
            return new Creation(query.detailsOf(replay.get()), false);
        }

        var receipt = receipts.findByIdAndWarehouseId(request.goodsReceiptId(), warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.RECEIPT_NOT_FOUND));
        var order = purchases.find(warehouseId, receipt.getPurchaseOrderId());
        var header = returns.saveAndFlush(new SupplierReturn(receipt, order.getSellerId(),
                request.idempotencyKey(), hash, actor.accountId()));
        var available = receiptBatches(receipt.getId());
        for (var line : request.lines()) {
            var batch = available.remove(line.goodsReceiptItemId());
            if (batch == null) {
                throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.RETURN_ITEM_INVALID);
            }
            items.save(new SupplierReturnItem(header.getId(), batch, line.quantity(), line.reason()));
        }
        history.save(new SupplierReturnStatusHistory(header, null, SupplierReturnAction.CREATED, null));
        return new Creation(query.detailsOf(header), true);
    }

    public SupplierReturnSummary dispatch(UUID warehouseId, UUID id, long version, ReceivingActor actor) {
        access.requireDispatcher(warehouseId, actor);
        var header = query.current(warehouseId, id, version);
        header.dispatch(actor.accountId());
        return recordChange(header, SupplierReturnAction.DISPATCHED, null);
    }

    public SupplierReturnSummary cancel(UUID warehouseId, UUID id, long version, ReceivingActor actor, String reason) {
        access.requireManager(warehouseId, actor);
        var header = query.current(warehouseId, id, version);
        header.cancel(actor.accountId());
        var reserved = receiptBatches(header.getGoodsReceiptId());
        for (var item : items.findBySupplierReturnIdOrderByIdAsc(id)) {
            reserved.get(item.getGoodsReceiptItemId()).releaseReturn(item.getQuantity());
        }
        return recordChange(header, SupplierReturnAction.CANCELLED, reason.strip());
    }

    private Map<UUID, GoodsReceiptItem> receiptBatches(UUID id) {
        var result = new HashMap<UUID, GoodsReceiptItem>();
        for (var item : batches.findByGoodsReceiptIdOrderByLineNumberAsc(id)) {
            result.put(item.getId(), item);
        }
        return result;
    }

    private SupplierReturnSummary recordChange(SupplierReturn header, SupplierReturnAction action, String reason) {
        returns.flush();
        history.save(new SupplierReturnStatusHistory(header, SupplierReturnStatus.READY_FOR_DISPATCH, action, reason));
        return SupplierReturnSummary.from(header);
    }
}
