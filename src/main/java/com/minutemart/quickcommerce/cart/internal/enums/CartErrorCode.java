package com.minutemart.quickcommerce.cart.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum CartErrorCode implements ErrorCode {
    CART_CUSTOMER_NOT_FOUND("Active customer profile not found."),
    CART_NOT_FOUND("Active cart not found."),
    CART_ADDRESS_REQUIRED("Set a delivery address before adding items."),
    CART_ADDRESS_NOT_FOUND("Delivery address not found."),
    CART_ADDRESS_UNSERVICEABLE("Delivery address is not currently serviceable."),
    CART_STORE_CHANGED("Delivery address resolves to a different store. Replace the cart to continue."),
    CART_VERSION_CONFLICT("Cart has changed. Reload before saving."),
    CART_SKU_NOT_FOUND("Catalog SKU not found."),
    CART_SKU_LIMIT_EXCEEDED("Cart cannot contain more than 500 SKUs."),
    CART_ITEM_NOT_FOUND("Cart item not found."),
    CART_QUANTITY_INVALID("Quantity must be between 1 and 99."),
    CART_INVALID("Cart request is invalid."),
    CART_NOT_VALID("Cart is not valid for checkout."),
    CART_FINGERPRINT_CONFLICT("Cart quote has changed. Re-evaluate before completing checkout.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
