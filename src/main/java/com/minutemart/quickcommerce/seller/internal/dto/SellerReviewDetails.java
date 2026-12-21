package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import java.time.Instant;

public record SellerReviewDetails(SellerRegistrationResponse registration, SellerAddressBook addresses,
        SellerClassification classification, Instant submittedAt) {

    public static SellerReviewDetails from(Seller seller, SellerAddressBook addresses) {
        var classification = seller.getFoodSupplier() == null ? null
                : new SellerClassification(seller.getFoodSupplier(), seller.getBusinessRegistrationRequired());
        return new SellerReviewDetails(SellerRegistrationResponse.from(seller), addresses,
                classification, seller.getSubmittedAt());
    }
}
