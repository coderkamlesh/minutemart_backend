package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReceivingLine(
        UUID id, UUID skuId, String skuCode, String skuName, String sellerSkuCode, BigDecimal packQuantity,
        String unitOfMeasure, boolean perishable, int orderedQuantity, int receivedQuantity,
        int acceptedQuantity, int rejectedQuantity, int creditedQuantity, int remainingQuantity) {

    public static ReceivingLine from(PurchaseOrderItem row) {
        return ReceivingLine.builder()
                .id(row.getId())
                .skuId(row.getSkuId())
                .skuCode(row.getSkuCode())
                .skuName(row.getSkuName())
                .sellerSkuCode(row.getSellerSkuCode())
                .packQuantity(row.getPackQuantity())
                .unitOfMeasure(row.getUnitOfMeasure())
                .perishable(row.isPerishable())
                .orderedQuantity(row.getOrderedQuantity())
                .receivedQuantity(row.getReceivedQuantity())
                .acceptedQuantity(row.getAcceptedQuantity())
                .rejectedQuantity(row.getRejectedQuantity())
                .creditedQuantity(row.getCreditedQuantity())
                .remainingQuantity(row.remainingToReceive())
                .build();
    }
}
