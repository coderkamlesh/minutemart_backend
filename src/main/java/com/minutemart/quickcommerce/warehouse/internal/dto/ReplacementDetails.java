package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnReplacement;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReplacementDetails(
        UUID id, UUID supplierReturnItemId, UUID replacementReceiptItemId, int quantity, UUID linkedBy,
        Instant linkedAt) {

    public static ReplacementDetails from(SupplierReturnReplacement row) {
        return ReplacementDetails.builder()
                .id(row.getId())
                .supplierReturnItemId(row.getSupplierReturnItemId())
                .replacementReceiptItemId(row.getReplacementReceiptItemId())
                .quantity(row.getQuantity())
                .linkedBy(row.getLinkedBy())
                .linkedAt(row.getLinkedAt())
                .build();
    }
}
