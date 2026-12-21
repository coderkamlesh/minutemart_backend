package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SellerRepository extends JpaRepository<Seller, UUID> {
    @Query("""
            select s from Seller s
            where (:status is null or s.status = :status) and (:type is null or s.sellerType = :type)
            order by s.createdAt desc, s.id
            """)
    Page<Seller> reviewQueue(@Param("status") SellerStatus status, @Param("type") SellerType type, Pageable pageable);

    Optional<Seller> findByOwnerAccountId(UUID ownerAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seller s where s.ownerAccountId = :owner")
    Optional<Seller> findByOwnerForUpdate(@Param("owner") UUID owner);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seller s where s.id = :id")
    Optional<Seller> findByIdForUpdate(@Param("id") UUID id);
}
