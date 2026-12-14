package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.SellerListingHistory;
import com.minutemart.quickcommerce.seller.internal.enums.ListingAction;
import com.minutemart.quickcommerce.seller.internal.enums.ListingActor;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ListingChange(
        UUID listingId,
        long listingVersion,
        ListingAction action,
        String sellerSkuCode,
        BigDecimal proposedSupplyPrice,
        BigDecimal approvedSupplyPrice,
        String currency,
        int minimumOrderQuantity,
        int leadTimeDays,
        ListingStatus status,
        UUID changedBy,
        ListingActor actorType,
        String reason,
        Instant createdAt) {

    public static ListingChange from(SellerListingHistory row, boolean showActor) {
        return ListingChange.builder()
                .listingId(row.getListingId())
                .listingVersion(row.getListingVersion())
                .action(row.getAction())
                .sellerSkuCode(row.getSellerSkuCode())
                .proposedSupplyPrice(row.getProposedSupplyPrice())
                .approvedSupplyPrice(row.getApprovedSupplyPrice())
                .currency(row.getCurrency())
                .minimumOrderQuantity(row.getMinimumOrderQuantity())
                .leadTimeDays(row.getLeadTimeDays())
                .status(row.getStatus())
                .changedBy(showActor ? row.getChangedBy() : null)
                .actorType(row.getActorType())
                .reason(row.getReason())
                .createdAt(row.getCreatedAt())
                .build();
    }
}
