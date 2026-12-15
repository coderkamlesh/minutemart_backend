package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PurchaseOrderLine(
        UUID id, int lineNumber, UUID skuId, UUID sellerListingId, long listingVersion, String skuCode,
        String skuName, String sellerSkuCode, BigDecimal packQuantity, String unitOfMeasure,
        BigDecimal packLengthCm, BigDecimal packWidthCm, BigDecimal packHeightCm,
        String storageType, boolean perishable, int minimumOrderQuantity, int leadTimeDays,
        int orderedQuantity, int receivedQuantity, int acceptedQuantity, int rejectedQuantity, int creditedQuantity,
        BigDecimal unitCost, BigDecimal lineAmount, BigDecimal taxAmount) {

    public static PurchaseOrderLine from(PurchaseOrderItem row) {
        return PurchaseOrderLine.builder()
                .id(row.getId())
                .lineNumber(row.getLineNumber())
                .skuId(row.getSkuId())
                .sellerListingId(row.getSellerListingId())
                .listingVersion(row.getListingVersion())
                .skuCode(row.getSkuCode())
                .skuName(row.getSkuName())
                .sellerSkuCode(row.getSellerSkuCode())
                .packQuantity(row.getPackQuantity())
                .unitOfMeasure(row.getUnitOfMeasure())
                .packLengthCm(row.getPackLengthCm())
                .packWidthCm(row.getPackWidthCm())
                .packHeightCm(row.getPackHeightCm())
                .storageType(row.getStorageType())
                .perishable(row.isPerishable())
                .minimumOrderQuantity(row.getMinimumOrderQuantity())
                .leadTimeDays(row.getLeadTimeDays())
                .orderedQuantity(row.getOrderedQuantity())
                .receivedQuantity(row.getReceivedQuantity())
                .acceptedQuantity(row.getAcceptedQuantity())
                .rejectedQuantity(row.getRejectedQuantity())
                .creditedQuantity(row.getCreditedQuantity())
                .unitCost(row.getUnitCost())
                .lineAmount(row.getLineAmount())
                .taxAmount(row.getTaxAmount())
                .build();
    }
}
