package com.minutemart.quickcommerce.delivery.internal.repository;

import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryPartner;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryPartnerRepository extends JpaRepository<DeliveryPartner, UUID> {
    @Query("select p.accountId from DeliveryPartner p where p.id = :partner and p.storeId = :store")
    Optional<UUID> accountForStore(@Param("partner") UUID partnerId, @Param("store") UUID storeId);

    boolean existsByIdAndStatus(UUID id, PartnerStatus status);

    Optional<DeliveryPartner> findByAccountId(UUID accountId);

    boolean existsByAccountIdAndStatus(UUID accountId, PartnerStatus status);

    Page<DeliveryPartner> findByStoreIdOrderByIdAsc(UUID storeId, Pageable pageable);
}
