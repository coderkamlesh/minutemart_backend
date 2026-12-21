package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.SellerListing;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SellerListingRepository extends JpaRepository<SellerListing, UUID> {
    boolean existsBySellerIdAndSkuId(UUID sellerId, UUID skuId);

    Optional<SellerListing> findBySellerIdAndId(UUID sellerId, UUID id);

    List<SellerListing> findBySellerIdAndIdIn(UUID sellerId, Set<UUID> ids);

    @Query("""
            select l from SellerListing l where l.sellerId = :sellerId
              and (:status is null or l.status = :status)
            order by l.createdAt desc, l.id
            """)
    Page<SellerListing> listings(@Param("sellerId") UUID sellerId, @Param("status") ListingStatus status,
            Pageable pageable);

    @Query("""
            select l from SellerListing l where l.skuId = :sku and l.status = :state
              and l.sellerId in (select s.id from Seller s where s.status = :sellerStatus)
            order by l.approvedSupplyPrice, l.leadTimeDays, l.id
            """)
    Page<SellerListing> offers(@Param("sku") UUID sku, @Param("state") ListingStatus state,
            @Param("sellerStatus") SellerStatus sellerStatus, Pageable pageable);
}
