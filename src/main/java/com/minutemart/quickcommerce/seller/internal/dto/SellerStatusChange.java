package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.SellerStatusHistory;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SellerStatusChange(SellerStatus previousStatus, SellerStatus newStatus, UUID changedBy,
        String reason, Instant createdAt, long version) {
    public static SellerStatusChange from(SellerStatusHistory row, boolean showActor) {
        return SellerStatusChange.builder()
                .previousStatus(row.getPreviousStatus()).newStatus(row.getNewStatus())
                .changedBy(showActor ? row.getChangedBy() : null)
                .reason(row.getReason()).createdAt(row.getCreatedAt()).version(row.getSellerVersion()).build();
    }
}
