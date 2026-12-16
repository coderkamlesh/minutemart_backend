package com.minutemart.quickcommerce.cart.internal.repository;

import com.minutemart.quickcommerce.cart.internal.entity.CartItem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, UUID> {

    List<CartItem> findAllByCartIdOrderByAddedAtAscSkuIdAsc(UUID cartId);

    Optional<CartItem> findByCartIdAndSkuId(UUID cartId, UUID skuId);

    long countByCartId(UUID cartId);
}
