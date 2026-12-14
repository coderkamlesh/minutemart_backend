package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.SellerAddress;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerAddressRepository extends JpaRepository<SellerAddress, UUID> {
    List<SellerAddress> findAllBySellerIdOrderByAddressTypeAscCreatedAtAscIdAsc(UUID sellerId);

    Optional<SellerAddress> findByIdAndSellerId(UUID id, UUID sellerId);

    Optional<SellerAddress> findBySellerIdAndAddressTypeAndDefaultAddressTrue(
            UUID sellerId, SellerAddressType addressType);

    Optional<SellerAddress> findFirstBySellerIdAndAddressTypeOrderByCreatedAtAscIdAsc(
            UUID sellerId, SellerAddressType addressType);

    List<SellerAddress> findBySellerIdInAndAddressTypeAndDefaultAddressTrue(Set<UUID> ids, SellerAddressType type);
}
