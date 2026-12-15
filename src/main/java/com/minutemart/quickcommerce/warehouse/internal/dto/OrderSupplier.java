package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import java.util.UUID;
import lombok.Builder;

@Builder
public record OrderSupplier(
        UUID sellerId, String sellerCode, String legalName, String gstNumber, String addressLine1,
        String addressLine2, String city, String state, String postalCode, String countryCode) {

    public static OrderSupplier from(PurchaseOrder row) {
        return OrderSupplier.builder()
                .sellerId(row.getSellerId())
                .sellerCode(row.getSellerCode())
                .legalName(row.getLegalName())
                .gstNumber(row.getGstNumber())
                .addressLine1(row.getAddressLine1())
                .addressLine2(row.getAddressLine2())
                .city(row.getCity())
                .state(row.getState())
                .postalCode(row.getPostalCode())
                .countryCode(row.getCountryCode())
                .build();
    }
}
