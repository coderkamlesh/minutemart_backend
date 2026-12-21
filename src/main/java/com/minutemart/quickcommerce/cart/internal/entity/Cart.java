package com.minutemart.quickcommerce.cart.internal.entity;

import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.cart.internal.enums.CartStatus;
import com.minutemart.quickcommerce.cart.internal.exception.CartException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "cart", schema = "cart")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cart {
    public static final Duration EXPIRY = Duration.ofDays(30);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "address_id", nullable = false)
    private UUID addressId;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CartStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    public Cart(UUID customerId, UUID addressId, UUID storeId, Instant now) {
        if (customerId == null || addressId == null || storeId == null || now == null) {
            throw invalid();
        }
        this.customerId = customerId;
        this.addressId = addressId;
        this.storeId = storeId;
        status = CartStatus.ACTIVE;
        expiresAt = now.plus(EXPIRY);
        createdAt = now;
        updatedAt = now;
    }

    public void requireVersion(long expected) {
        if (version != expected) {
            throw new CartException(HttpStatus.CONFLICT, CartErrorCode.CART_VERSION_CONFLICT);
        }
    }

    public boolean isExpired(Instant now) {
        return status == CartStatus.ACTIVE && !expiresAt.isAfter(now);
    }

    public void updateAddress(UUID addressId, Instant now) {
        if (addressId == null || now == null) {
            throw invalid();
        }
        this.addressId = addressId;
        touch(now);
    }

    public void replaceStore(UUID addressId, UUID storeId, Instant now) {
        if (addressId == null || storeId == null || now == null) {
            throw invalid();
        }
        this.addressId = addressId;
        this.storeId = storeId;
        touch(now);
    }

    public void touch(Instant now) {
        if (now == null) {
            throw invalid();
        }
        updatedAt = now;
        expiresAt = now.plus(EXPIRY);
    }

    public void expire(Instant now) {
        if (status != CartStatus.ACTIVE || now == null) {
            throw invalid();
        }
        status = CartStatus.EXPIRED;
        updatedAt = now;
    }

    public void complete(Instant now) {
        if (status != CartStatus.ACTIVE || now == null) {
            throw invalid();
        }
        status = CartStatus.COMPLETED;
        updatedAt = now;
    }

    private static CartException invalid() {
        return new CartException(HttpStatus.BAD_REQUEST, CartErrorCode.CART_INVALID);
    }
}
