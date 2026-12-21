package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import java.util.List;

public record PurchaseOrderDetails(PurchaseOrderSummary order, OrderSupplier supplier, OrderAgreement agreement,
        List<PurchaseOrderLine> items) {

    public static PurchaseOrderDetails from(PurchaseOrder order, List<PurchaseOrderItem> items) {
        return new PurchaseOrderDetails(PurchaseOrderSummary.from(order), OrderSupplier.from(order),
                OrderAgreement.from(order), items.stream().map(PurchaseOrderLine::from).toList());
    }
}
