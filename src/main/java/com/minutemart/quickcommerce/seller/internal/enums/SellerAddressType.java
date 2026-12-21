package com.minutemart.quickcommerce.seller.internal.enums;

public enum SellerAddressType {
    REGISTERED,
    BILLING,
    PICKUP,
    RETURN;

    public boolean allowsMultiple() {
        return this == PICKUP || this == RETURN;
    }
}
