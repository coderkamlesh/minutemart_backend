package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SellerAgreementRepository extends JpaRepository<SellerAgreement, UUID> {
    Optional<SellerAgreement> findBySellerIdAndId(UUID sellerId, UUID id);

    List<SellerAgreement> findBySellerIdOrderByCreatedAtDesc(UUID sellerId);

    List<SellerAgreement> findBySellerIdAndStatusNotOrderByCreatedAtDesc(UUID sellerId, AgreementStatus status);

    @Query("select a.sellerId from SellerAgreement a where a.id = :id")
    UUID sellerIdOf(@Param("id") UUID id);

    @Query("""
            select a from SellerAgreement a
            where a.sellerId = :seller and a.status = :status
              and a.effectiveFrom <= :until and a.effectiveUntil >= :start
            """)
    List<SellerAgreement> overlapping(@Param("seller") UUID sellerId, @Param("status") AgreementStatus status,
            @Param("start") LocalDate start, @Param("until") LocalDate until);

    @Query("""
            select a.sellerId from SellerAgreement a
            where a.sellerId in :ids and a.status = :status
              and a.effectiveFrom <= :today and a.effectiveUntil >= :today
            group by a.sellerId having count(a) = 1
            """)
    Set<UUID> withCurrentAgreement(@Param("ids") Set<UUID> ids, @Param("status") AgreementStatus status,
            @Param("today") LocalDate today);
}
