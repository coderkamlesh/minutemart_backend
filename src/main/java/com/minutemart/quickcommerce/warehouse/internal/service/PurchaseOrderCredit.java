package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.RecordCreditNoteRequest;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderStatusHistory;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturn;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnItem;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderStatusHistoryRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PurchaseOrderCredit {
    private final PurchaseOrderQuery purchases;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderItemRepository orderItems;
    private final PurchaseOrderStatusHistoryRepository orderHistory;

    void apply(SupplierReturn header, SupplierReturnItem item,
            RecordCreditNoteRequest request, UUID actor) {
        var order = purchases.find(header.getWarehouseId(), header.getPurchaseOrderId());
        var previous = order.getStatus();
        var lines = orderItems.findByPurchaseOrderIdOrderByLineNumberAsc(order.getId());
        var line = lines.stream().filter(row -> row.getId().equals(item.getPurchaseOrderItemId()))
                .findFirst().orElseThrow(() -> new WarehouseException(
                        HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_CREDIT_INVALID));
        line.credit(request.quantity(), request.amount());
        order.recordCredit(lines, actor, Instant.now());
        if (previous != order.getStatus()) {
            orders.flush();
            orderHistory.save(new PurchaseOrderStatusHistory(order, previous, header.getReturnNumber()));
        }
    }
}
