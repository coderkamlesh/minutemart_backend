package com.minutemart.quickcommerce.cart.api;

public enum CartInvalidReason {
    EMPTY_CART,
    ADDRESS_REQUIRED,
    ADDRESS_UNSERVICEABLE,
    STORE_CHANGED,
    SKU_UNAVAILABLE,
    OUT_OF_STOCK,
    PRICE_UNAVAILABLE
}
