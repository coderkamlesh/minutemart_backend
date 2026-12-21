package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.SellerListing;
import com.minutemart.quickcommerce.seller.internal.enums.ListingActor;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ListingResponse(
        UUID id,
        UUID sellerId,
        UUID skuId,
        String sellerSkuCode,
        BigDecimal proposedSupplyPrice,
        BigDecimal approvedSupplyPrice,
        String currency,
        int minimumOrderQuantity,
        int leadTimeDays,
        ListingStatus status,
        boolean priceRevisionPending,
        ListingActor createdByType,
        Instant approvedAt,
        String rejectionReason,
        String deactivationReason,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public static ListingResponse from(SellerListing row) {
        return ListingResponse.builder()
                .id(row.getId())
                .sellerId(row.getSellerId())
                .skuId(row.getSkuId())
                .sellerSkuCode(row.getSellerSkuCode())
                .proposedSupplyPrice(row.getProposedSupplyPrice())
                .approvedSupplyPrice(row.getApprovedSupplyPrice())
                .currency(row.getCurrency())
                .minimumOrderQuantity(row.getMinimumOrderQuantity())
                .leadTimeDays(row.getLeadTimeDays())
                .status(row.getStatus())
                .priceRevisionPending(row.isPriceRevisionPending())
                .createdByType(row.getCreatedByType())
                .approvedAt(row.getApprovedAt())
                .rejectionReason(row.getRejectionReason())
                .deactivationReason(row.getDeactivationReason())
                .createdAt(row.getCreatedAt())
                .updatedAt(row.getUpdatedAt())
                .version(row.getVersion())
                .build();
    }
}
