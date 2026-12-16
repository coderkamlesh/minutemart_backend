package com.minutemart.quickcommerce.cart.internal.service;

import com.minutemart.quickcommerce.cart.api.CartApi;
import com.minutemart.quickcommerce.cart.api.CartCheckout;
import com.minutemart.quickcommerce.cart.internal.entity.Cart;
import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.cart.internal.enums.CartStatus;
import com.minutemart.quickcommerce.cart.internal.exception.CartException;
import com.minutemart.quickcommerce.cart.internal.repository.CartRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CartQueryService implements CartApi {
    private final CartRepository carts;
    private final CartQuoteService quotes;

    @Override
    @Transactional(readOnly = true)
    public CartCheckout evaluateCheckout(UUID customerId) {
        if (customerId == null) {
            throw new CartException(HttpStatus.BAD_REQUEST, CartErrorCode.CART_INVALID);
        }
        Instant now = Instant.now();
        Cart cart = carts.findByCustomerIdAndStatus(customerId, CartStatus.ACTIVE)
                .filter(active -> !active.isExpired(now))
                .orElseThrow(() -> new CartException(HttpStatus.NOT_FOUND, CartErrorCode.CART_NOT_FOUND));
        return quotes.checkout(cart, customerId, now);
    }

    @Override
    @Transactional
    public CartCheckout completeCheckout(UUID customerId, long expectedRevision, String expectedFingerprint) {
        if (customerId == null || expectedFingerprint == null || expectedFingerprint.isBlank()) {
            throw new CartException(HttpStatus.BAD_REQUEST, CartErrorCode.CART_INVALID);
        }
        Instant now = Instant.now();
        Cart cart = carts.findByCustomerIdAndStatusForUpdate(customerId, CartStatus.ACTIVE)
                .orElseThrow(() -> new CartException(HttpStatus.NOT_FOUND, CartErrorCode.CART_NOT_FOUND));
        if (cart.isExpired(now)) {
            throw new CartException(HttpStatus.NOT_FOUND, CartErrorCode.CART_NOT_FOUND);
        }
        cart.requireVersion(expectedRevision);
        CartCheckout checkout = quotes.checkout(cart, customerId, now);
        if (!checkout.valid()) {
            throw new CartException(HttpStatus.CONFLICT, CartErrorCode.CART_NOT_VALID);
        }
        if (!checkout.fingerprint().equals(expectedFingerprint)) {
            throw new CartException(HttpStatus.CONFLICT, CartErrorCode.CART_FINGERPRINT_CONFLICT);
        }
        cart.complete(now);
        carts.flush();
        return checkout;
    }

    @Override
    @Transactional
    public void completePurchasedCart(UUID customerId, UUID cartId, long revision) {
        if (customerId == null || cartId == null || revision < 0) {
            throw new CartException(HttpStatus.BAD_REQUEST, CartErrorCode.CART_INVALID);
        }
        carts.findByCustomerIdAndStatusForUpdate(customerId, CartStatus.ACTIVE)
                .filter(cart -> cartId.equals(cart.getId()) && cart.getVersion() == revision)
                .ifPresent(cart -> cart.complete(Instant.now()));
    }
}
