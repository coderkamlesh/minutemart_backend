package com.minutemart.quickcommerce.cart.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.cart.internal.exception.CartException;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CartItemTest {
    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-16T11:00:00Z");
    private final UUID cart = UUID.randomUUID();
    private final UUID sku = UUID.randomUUID();

    @Test
    void createsItemWithValidQuantity() {
        var row = new CartItem(cart, sku, 2, NOW);

        assertThat(row.getCartId()).isEqualTo(cart);
        assertThat(row.getSkuId()).isEqualTo(sku);
        assertThat(row.getQuantity()).isEqualTo(2);
        assertThat(row.getAddedAt()).isEqualTo(NOW);
        assertThat(row.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void rejectsInvalidQuantityAndReferences() {
        assertInvalidQuantity(() -> new CartItem(cart, sku, 0, NOW));
        assertInvalidQuantity(() -> new CartItem(cart, sku, 100, NOW));
        assertInvalidQuantity(() -> CartItem.requireQuantity(0));
        assertInvalidQuantity(() -> CartItem.requireQuantity(100));
        assertInvalidRequest(() -> new CartItem(null, sku, 1, NOW));
        assertInvalidRequest(() -> new CartItem(cart, null, 1, NOW));
        assertInvalidRequest(() -> new CartItem(cart, sku, 1, null));
    }

    @Test
    void quantityChangeUpdatesTimestamp() {
        var row = new CartItem(cart, sku, 1, NOW);
        row.changeQuantity(99, LATER);
        assertThat(row.getQuantity()).isEqualTo(99);
        assertThat(row.getUpdatedAt()).isEqualTo(LATER);
        assertInvalidQuantity(() -> row.changeQuantity(0, LATER));
        assertInvalidRequest(() -> row.changeQuantity(5, null));
    }

    private static void assertInvalidQuantity(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CartException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(CartErrorCode.CART_QUANTITY_INVALID);
            assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        });
    }

    private static void assertInvalidRequest(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CartException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(CartErrorCode.CART_INVALID);
            assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        });
    }
}
