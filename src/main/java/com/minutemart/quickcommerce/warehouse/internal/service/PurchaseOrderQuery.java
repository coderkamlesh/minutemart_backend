package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderChange;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderSummary;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderStatusHistoryRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PurchaseOrderQuery {
    private final StorageLocations locations;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderItemRepository items;
    private final PurchaseOrderStatusHistoryRepository history;

    public PurchaseOrderPage list(UUID warehouseId, PurchaseOrderStatus status, UUID sellerId, int page, int size) {
        locations.find(warehouseId);
        var result = orders.list(warehouseId, status, sellerId, WarehousePaging.request(page, size));
        return new PurchaseOrderPage(result.getContent().stream().map(PurchaseOrderSummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public PurchaseOrderDetails details(UUID warehouseId, UUID id) {
        var order = find(warehouseId, id);
        return PurchaseOrderDetails.from(order, items.findByPurchaseOrderIdOrderByLineNumberAsc(id));
    }

    public List<PurchaseOrderChange> history(UUID warehouseId, UUID id) {
        find(warehouseId, id);
        return history.findByPurchaseOrderIdOrderByOrderVersionDesc(id).stream()
                .map(PurchaseOrderChange::from).toList();
    }

    PurchaseOrder find(UUID warehouseId, UUID id) {
        return orders.findByIdAndWarehouseId(id, warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.PURCHASE_ORDER_NOT_FOUND));
    }
}
