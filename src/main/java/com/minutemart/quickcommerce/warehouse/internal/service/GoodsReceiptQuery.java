package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptLine;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptSummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingLine;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingOrder;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingOrderPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingSummary;
import com.minutemart.quickcommerce.warehouse.internal.enums.GoodsReceiptStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class GoodsReceiptQuery {
    private final WarehouseStaffAccess access;
    private final PurchaseOrderQuery purchases;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderItemRepository orderItems;
    private final GoodsReceiptRepository receipts;
    private final GoodsReceiptItemRepository items;

    public ReceivingOrderPage pending(UUID warehouseId, ReceivingActor actor, int page, int size) {
        access.requireReceivingRead(warehouseId, actor);
        var result = orders.pendingReceipt(warehouseId, PurchaseOrderStatus.ISSUED,
                PurchaseOrderStatus.PARTIALLY_RECEIVED, WarehousePaging.request(page, size));
        return new ReceivingOrderPage(result.getContent().stream().map(ReceivingOrder::from).toList(),
                page, size, result.getTotalElements());
    }

    public ReceivingSummary summary(UUID warehouseId, UUID orderId, ReceivingActor actor) {
        access.requireReceivingRead(warehouseId, actor);
        var order = purchases.find(warehouseId, orderId);
        var lines = orderItems.findByPurchaseOrderIdOrderByLineNumberAsc(orderId);
        return new ReceivingSummary(ReceivingOrder.from(order), lines.stream().map(ReceivingLine::from).toList());
    }

    public GoodsReceiptPage list(UUID warehouseId, ReceivingActor actor, GoodsReceiptStatus status,
            UUID orderId, int page, int size) {
        access.requireReceivingRead(warehouseId, actor);
        if (orderId != null) {
            purchases.find(warehouseId, orderId);
        }
        var result = receipts.list(warehouseId, status, orderId, WarehousePaging.request(page, size));
        return new GoodsReceiptPage(result.getContent().stream().map(GoodsReceiptSummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public GoodsReceiptDetails details(UUID warehouseId, UUID id, ReceivingActor actor) {
        access.requireReceivingRead(warehouseId, actor);
        var receipt = receipts.findByIdAndWarehouseId(id, warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.RECEIPT_NOT_FOUND));
        var lines = items.findByGoodsReceiptIdOrderByLineNumberAsc(id);
        return new GoodsReceiptDetails(GoodsReceiptSummary.from(receipt),
                lines.stream().map(GoodsReceiptLine::from).toList());
    }
}
