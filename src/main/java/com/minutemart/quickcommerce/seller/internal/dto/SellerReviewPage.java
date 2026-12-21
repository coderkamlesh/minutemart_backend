package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

public record SellerReviewPage(List<Entry> sellers, int page, int size, long total) {
    @Builder
    public record Entry(UUID id, String sellerCode, String legalName, SellerType sellerType, SellerStatus status,
            Instant submittedAt, long version) {
        public static Entry from(Seller seller) {
            return Entry.builder().id(seller.getId()).sellerCode(seller.getSellerCode()).legalName(seller.getLegalName())
                    .sellerType(seller.getSellerType()).status(seller.getStatus()).submittedAt(seller.getSubmittedAt())
                    .version(seller.getVersion()).build();
        }
    }
}
