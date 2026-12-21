package com.minutemart.quickcommerce.cart.internal.service;

import com.minutemart.quickcommerce.cart.internal.dto.AddCartItemRequest;
import com.minutemart.quickcommerce.cart.internal.dto.CartResponse;
import com.minutemart.quickcommerce.cart.internal.dto.SetCartAddressRequest;
import com.minutemart.quickcommerce.cart.internal.dto.SetCartItemRequest;
import com.minutemart.quickcommerce.cart.internal.entity.Cart;
import com.minutemart.quickcommerce.cart.internal.entity.CartItem;
import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.cart.internal.enums.CartStatus;
import com.minutemart.quickcommerce.cart.internal.exception.CartException;
import com.minutemart.quickcommerce.cart.internal.repository.CartItemRepository;
import com.minutemart.quickcommerce.cart.internal.repository.CartRepository;
import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.customer.api.CustomerIdentityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityDecision;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CartService {
    private static final int MAX_LINES = 500;

    private final CustomerIdentityApi identities;
    private final CatalogSkuApi catalog;
    private final ServiceabilityApi serviceability;
    private final CartRepository carts;
    private final CartItemRepository items;
    private final CartQuoteService quotes;

    public CartResponse getCart(UUID accountId) {
        UUID customerId = customerId(accountId);
        Instant now = Instant.now();
        Cart cart = carts.findByCustomerIdAndStatus(customerId, CartStatus.ACTIVE).orElse(null);
        if (cart != null && cart.isExpired(now)) {
            cart.expire(now);
            carts.flush();
            cart = null;
        }
        return quotes.quote(cart, customerId, now);
    }

    public CartResponse setAddress(UUID accountId, long expectedRevision, SetCartAddressRequest request) {
        if (request == null || request.addressId() == null) {
            throw invalid();
        }
        UUID customerId = customerId(accountId);
        Instant now = Instant.now();
        Cart cart = lockActive(customerId, now);
        if (cart == null) {
            if (expectedRevision != 0L) {
                throw versionConflict();
            }
        } else {
            cart.requireVersion(expectedRevision);
        }

        ServiceabilityDecision decision = serviceability.resolve(customerId, request.addressId());
        if (decision == null || decision.outcome() == ServiceabilityOutcome.INVALID_ADDRESS) {
            throw new CartException(HttpStatus.NOT_FOUND, CartErrorCode.CART_ADDRESS_NOT_FOUND);
        }
        if (decision.outcome() != ServiceabilityOutcome.SERVICEABLE || decision.storeId() == null) {
            throw new CartException(HttpStatus.UNPROCESSABLE_CONTENT,
                    CartErrorCode.CART_ADDRESS_UNSERVICEABLE);
        }
        UUID storeId = decision.storeId();

        if (cart == null) {
            Cart created = new Cart(customerId, request.addressId(), storeId, now);
            try {
                cart = carts.saveAndFlush(created);
            } catch (DataIntegrityViolationException race) {
                throw versionConflict();
            }
        } else if (!cart.getStoreId().equals(storeId)) {
            List<CartItem> existing = items.findAllByCartIdOrderByAddedAtAscSkuIdAsc(cart.getId());
            if (!existing.isEmpty() && !request.replace()) {
                throw new CartException(HttpStatus.CONFLICT, CartErrorCode.CART_STORE_CHANGED);
            }
            if (!existing.isEmpty()) {
                items.deleteAll(existing);
                items.flush();
            }
            cart.replaceStore(request.addressId(), storeId, now);
            carts.flush();
        } else {
            cart.updateAddress(request.addressId(), now);
            carts.flush();
        }
        return quotes.quote(cart, customerId, now);
    }

    public CartResponse addItem(UUID accountId, long expectedRevision, AddCartItemRequest request) {
        if (request == null || request.skuId() == null || request.quantity() == null) {
            throw invalid();
        }
        int quantity = CartItem.requireQuantity(request.quantity());
        UUID customerId = customerId(accountId);
        Instant now = Instant.now();
        Cart cart = lockActive(customerId, now);
        if (cart == null) {
            throw new CartException(HttpStatus.CONFLICT, CartErrorCode.CART_ADDRESS_REQUIRED);
        }
        cart.requireVersion(expectedRevision);
        if (catalog.findSku(request.skuId()).isEmpty()) {
            throw new CartException(HttpStatus.NOT_FOUND, CartErrorCode.CART_SKU_NOT_FOUND);
        }

        CartItem existing = items.findByCartIdAndSkuId(cart.getId(), request.skuId()).orElse(null);
        if (existing != null) {
            int next = existing.getQuantity() + quantity;
            if (next > CartItem.MAX_QUANTITY) {
                throw new CartException(HttpStatus.BAD_REQUEST, CartErrorCode.CART_QUANTITY_INVALID);
            }
            existing.changeQuantity(next, now);
            items.flush();
        } else {
            if (items.countByCartId(cart.getId()) >= MAX_LINES) {
                throw new CartException(HttpStatus.CONFLICT, CartErrorCode.CART_SKU_LIMIT_EXCEEDED);
            }
            items.saveAndFlush(new CartItem(cart.getId(), request.skuId(), quantity, now));
        }
        cart.touch(now);
        carts.flush();
        return quotes.quote(cart, customerId, now);
    }

    public CartResponse setItemQuantity(UUID accountId, long expectedRevision, UUID skuId,
            SetCartItemRequest request) {
        if (skuId == null || request == null || request.quantity() == null) {
            throw invalid();
        }
        int quantity = CartItem.requireQuantity(request.quantity());
        UUID customerId = customerId(accountId);
        Instant now = Instant.now();
        Cart cart = lockActive(customerId, now);
        if (cart == null) {
            throw notFound();
        }
        cart.requireVersion(expectedRevision);
        CartItem item = items.findByCartIdAndSkuId(cart.getId(), skuId)
                .orElseThrow(() -> new CartException(HttpStatus.NOT_FOUND, CartErrorCode.CART_ITEM_NOT_FOUND));
        item.changeQuantity(quantity, now);
        items.flush();
        cart.touch(now);
        carts.flush();
        return quotes.quote(cart, customerId, now);
    }

    public CartResponse removeItem(UUID accountId, long expectedRevision, UUID skuId) {
        if (skuId == null) {
            throw invalid();
        }
        UUID customerId = customerId(accountId);
        Instant now = Instant.now();
        Cart cart = lockActive(customerId, now);
        if (cart == null) {
            throw notFound();
        }
        cart.requireVersion(expectedRevision);
        CartItem item = items.findByCartIdAndSkuId(cart.getId(), skuId)
                .orElseThrow(() -> new CartException(HttpStatus.NOT_FOUND, CartErrorCode.CART_ITEM_NOT_FOUND));
        items.delete(item);
        items.flush();
        cart.touch(now);
        carts.flush();
        return quotes.quote(cart, customerId, now);
    }

    public CartResponse clearItems(UUID accountId, long expectedRevision) {
        UUID customerId = customerId(accountId);
        Instant now = Instant.now();
        Cart cart = lockActive(customerId, now);
        if (cart == null) {
            throw notFound();
        }
        cart.requireVersion(expectedRevision);
        List<CartItem> existing = items.findAllByCartIdOrderByAddedAtAscSkuIdAsc(cart.getId());
        if (!existing.isEmpty()) {
            items.deleteAll(existing);
            items.flush();
        }
        cart.touch(now);
        carts.flush();
        return quotes.quote(cart, customerId, now);
    }

    private Cart lockActive(UUID customerId, Instant now) {
        Cart cart = carts.findByCustomerIdAndStatusForUpdate(customerId, CartStatus.ACTIVE).orElse(null);
        if (cart != null && cart.isExpired(now)) {
            cart.expire(now);
            carts.flush();
            return null;
        }
        return cart;
    }

    private UUID customerId(UUID accountId) {
        return identities.findActiveCustomerIdByAccountId(accountId)
                .orElseThrow(() -> new CartException(HttpStatus.NOT_FOUND,
                        CartErrorCode.CART_CUSTOMER_NOT_FOUND));
    }

    private static CartException invalid() {
        return new CartException(HttpStatus.BAD_REQUEST, CartErrorCode.CART_INVALID);
    }

    private static CartException versionConflict() {
        return new CartException(HttpStatus.CONFLICT, CartErrorCode.CART_VERSION_CONFLICT);
    }

    private static CartException notFound() {
        return new CartException(HttpStatus.NOT_FOUND, CartErrorCode.CART_NOT_FOUND);
    }
}
