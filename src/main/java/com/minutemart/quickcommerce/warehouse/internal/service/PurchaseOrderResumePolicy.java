package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.seller.api.SellerTradingApi;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderItemRepository;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PurchaseOrderResumePolicy {
    private final SellerTradingApi trading;
    private final CatalogSkuApi catalog;
    private final PurchaseOrderItemRepository items;

    void requireEligible(PurchaseOrder order) {
        trading.requireEligible(order.getSellerId());
        var ids = items.findByPurchaseOrderIdOrderByLineNumberAsc(order.getId()).stream()
                .map(PurchaseOrderItem::getSkuId).collect(Collectors.toSet());
        var current = catalog.findSkusByIds(ids);
        if (ids.isEmpty() || ids.stream().anyMatch(id ->
                !current.containsKey(id) || current.get(id).status() != SkuStatus.ACTIVE)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.PURCHASE_ORDER_SKU_INACTIVE);
        }
    }
}
