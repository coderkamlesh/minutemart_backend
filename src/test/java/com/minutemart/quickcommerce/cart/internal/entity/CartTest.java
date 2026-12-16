package com.minutemart.quickcommerce.cart.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.cart.internal.enums.CartStatus;
import com.minutemart.quickcommerce.cart.internal.exception.CartException;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CartTest {
    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-17T10:00:00Z");
    private final UUID customer = UUID.randomUUID();
    private final UUID address = UUID.randomUUID();
    private final UUID store = UUID.randomUUID();

    private Cart cart() {
        return new Cart(customer, address, store, NOW);
    }

    @Test
    void createsActiveCartWithThirtyDayExpiry() {
        var row = cart();

        assertThat(row.getCustomerId()).isEqualTo(customer);
        assertThat(row.getAddressId()).isEqualTo(address);
        assertThat(row.getStoreId()).isEqualTo(store);
        assertThat(row.getStatus()).isEqualTo(CartStatus.ACTIVE);
        assertThat(row.getCreatedAt()).isEqualTo(NOW);
        assertThat(row.getUpdatedAt()).isEqualTo(NOW);
        assertThat(row.getExpiresAt()).isEqualTo(NOW.plus(Cart.EXPIRY));
        assertThat(row.getVersion()).isZero();
    }

    @Test
    void rejectsMissingReferences() {
        assertInvalid(() -> new Cart(null, address, store, NOW));
        assertInvalid(() -> new Cart(customer, null, store, NOW));
        assertInvalid(() -> new Cart(customer, address, null, NOW));
        assertInvalid(() -> new Cart(customer, address, store, null));
    }

    @Test
    void staleVersionIsAConflict() {
        var row = cart();
        row.requireVersion(0);
        assertConflict(() -> row.requireVersion(1), CartErrorCode.CART_VERSION_CONFLICT, HttpStatus.CONFLICT);
    }

    @Test
    void addressAndStoreChangesTouchExpiry() {
        var row = cart();
        var nextAddress = UUID.randomUUID();
        var nextStore = UUID.randomUUID();

        row.updateAddress(nextAddress, LATER);
        assertThat(row.getAddressId()).isEqualTo(nextAddress);
        assertThat(row.getStoreId()).isEqualTo(store);
        assertThat(row.getUpdatedAt()).isEqualTo(LATER);
        assertThat(row.getExpiresAt()).isEqualTo(LATER.plus(Cart.EXPIRY));

        row.replaceStore(nextAddress, nextStore, LATER.plusSeconds(1));
        assertThat(row.getStoreId()).isEqualTo(nextStore);
        assertThat(row.getUpdatedAt()).isEqualTo(LATER.plusSeconds(1));
        assertInvalid(() -> row.updateAddress(null, LATER));
        assertInvalid(() -> row.replaceStore(nextAddress, null, LATER));
        assertInvalid(() -> row.touch(null));
    }

    @Test
    void expiryAndCompletionAreGuardedTransitions() {
        var row = cart();
        assertThat(row.isExpired(NOW.plus(Cart.EXPIRY))).isTrue();
        assertThat(row.isExpired(NOW.plus(Cart.EXPIRY).minusMillis(1))).isFalse();

        row.expire(LATER);
        assertThat(row.getStatus()).isEqualTo(CartStatus.EXPIRED);
        assertThat(row.isExpired(LATER.plusSeconds(1))).isFalse();
        assertInvalid(() -> row.expire(LATER));
        assertInvalid(() -> row.complete(LATER));

        var completed = cart();
        completed.complete(LATER);
        assertThat(completed.getStatus()).isEqualTo(CartStatus.COMPLETED);
        assertThat(completed.getUpdatedAt()).isEqualTo(LATER);
        assertInvalid(() -> completed.complete(LATER));
        assertInvalid(() -> completed.expire(LATER));
    }

    private static void assertInvalid(ThrowingCallable call) {
        assertConflict(call, CartErrorCode.CART_INVALID, HttpStatus.BAD_REQUEST);
    }

    private static void assertConflict(ThrowingCallable call, CartErrorCode code, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CartException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(code);
            assertThat(ex.getStatus()).isEqualTo(status);
        });
    }
}
