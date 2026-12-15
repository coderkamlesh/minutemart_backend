package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.QualityInspection;
import com.minutemart.quickcommerce.warehouse.internal.enums.InspectionResult;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record InspectionDetails(
        UUID id, UUID goodsReceiptItemId, UUID inspectedBy, InspectionResult result, int acceptedQuantity,
        int rejectedQuantity, String rejectionReason, Instant inspectedAt) {

    public static InspectionDetails from(QualityInspection row) {
        return InspectionDetails.builder()
                .id(row.getId())
                .goodsReceiptItemId(row.getGoodsReceiptItemId())
                .inspectedBy(row.getInspectedBy())
                .result(row.getResult())
                .acceptedQuantity(row.getAcceptedQuantity())
                .rejectedQuantity(row.getRejectedQuantity())
                .rejectionReason(row.getRejectionReason())
                .inspectedAt(row.getInspectedAt())
                .build();
    }
}
