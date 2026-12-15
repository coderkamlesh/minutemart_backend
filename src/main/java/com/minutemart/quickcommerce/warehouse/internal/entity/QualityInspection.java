package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.InspectionResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "quality_inspection", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class QualityInspection {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "goods_receipt_item_id", nullable = false, updatable = false)
    private UUID goodsReceiptItemId;

    @Column(name = "inspected_by", nullable = false, updatable = false)
    private UUID inspectedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 24)
    private InspectionResult result;

    @Column(name = "accepted_quantity", nullable = false, updatable = false)
    private int acceptedQuantity;

    @Column(name = "rejected_quantity", nullable = false, updatable = false)
    private int rejectedQuantity;

    @Column(name = "rejection_reason", updatable = false, length = 500)
    private String rejectionReason;

    @Column(name = "inspected_at", nullable = false, updatable = false)
    private Instant inspectedAt;

    QualityInspection(GoodsReceiptItem item, String reason, UUID inspector, Instant inspectedAt) {
        goodsReceiptItemId = item.getId();
        inspectedBy = inspector;
        this.inspectedAt = inspectedAt;
        acceptedQuantity = item.getAcceptedQuantity();
        rejectedQuantity = item.getRejectedQuantity();
        rejectionReason = rejectedQuantity > 0 ? reason.strip() : null;
        if (rejectedQuantity == 0) {
            result = InspectionResult.ACCEPTED;
        } else if (acceptedQuantity == 0) {
            result = InspectionResult.REJECTED;
        } else {
            result = InspectionResult.PARTIALLY_ACCEPTED;
        }
    }
}
