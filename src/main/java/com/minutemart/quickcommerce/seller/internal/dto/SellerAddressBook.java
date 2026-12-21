package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.SellerAddress;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import java.util.List;
import java.util.UUID;

public record SellerAddressBook(
        List<SellerAddressResponse> addresses, UUID registeredAddressId, UUID effectiveBillingAddressId) {

    public static SellerAddressBook from(List<SellerAddress> addresses) {
        UUID registered = null;
        UUID billing = null;
        for (SellerAddress address : addresses) {
            if (address.getAddressType() == SellerAddressType.REGISTERED) {
                registered = address.getId();
            } else if (address.getAddressType() == SellerAddressType.BILLING) {
                billing = address.getId();
            }
        }
        return new SellerAddressBook(addresses.stream().map(SellerAddressResponse::from).toList(),
                registered, billing == null ? registered : billing);
    }
}
