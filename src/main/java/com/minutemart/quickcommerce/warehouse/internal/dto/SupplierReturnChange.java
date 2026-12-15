package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnStatusHistory;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnAction;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SupplierReturnChange(
        UUID id, UUID supplierReturnId, long returnVersion, SupplierReturnStatus previousStatus,
        SupplierReturnStatus newStatus, SupplierReturnAction action, UUID supplierReturnItemId,
        Integer quantity, String creditNoteReference, BigDecimal creditAmount, String reason,
        UUID changedBy, Instant changedAt) {

    public static SupplierReturnChange from(SupplierReturnStatusHistory row) {
        return SupplierReturnChange.builder()
                .id(row.getId())
                .supplierReturnId(row.getSupplierReturnId())
                .returnVersion(row.getReturnVersion())
                .previousStatus(row.getPreviousStatus())
                .newStatus(row.getNewStatus())
                .action(row.getAction())
                .supplierReturnItemId(row.getSupplierReturnItemId())
                .quantity(row.getQuantity())
                .creditNoteReference(row.getCreditNoteReference())
                .creditAmount(row.getCreditAmount())
                .reason(row.getReason())
                .changedBy(row.getChangedBy())
                .changedAt(row.getChangedAt())
                .build();
    }
}
