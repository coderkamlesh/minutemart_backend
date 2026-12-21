package com.minutemart.quickcommerce.cart.internal.entity;

import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.cart.internal.exception.CartException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "cart_item", schema = "cart")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CartItem {
    public static final int MIN_QUANTITY = 1;
    public static final int MAX_QUANTITY = 99;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "cart_id", nullable = false, updatable = false)
    private UUID cartId;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public CartItem(UUID cartId, UUID skuId, int quantity, Instant now) {
        if (cartId == null || skuId == null || now == null) {
            throw invalid();
        }
        this.cartId = cartId;
        this.skuId = skuId;
        this.quantity = requireQuantity(quantity);
        addedAt = now;
        updatedAt = now;
    }

    public void changeQuantity(int quantity, Instant now) {
        if (now == null) {
            throw invalid();
        }
        this.quantity = requireQuantity(quantity);
        updatedAt = now;
    }

    public static int requireQuantity(int quantity) {
        if (quantity < MIN_QUANTITY || quantity > MAX_QUANTITY) {
            throw new CartException(HttpStatus.BAD_REQUEST, CartErrorCode.CART_QUANTITY_INVALID);
        }
        return quantity;
    }

    private static CartException invalid() {
        return new CartException(HttpStatus.BAD_REQUEST, CartErrorCode.CART_INVALID);
    }
}
