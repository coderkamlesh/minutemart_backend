package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.SellerListingHistory;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerListingHistoryRepository extends JpaRepository<SellerListingHistory, UUID> {
    Page<SellerListingHistory> findByListingIdOrderByListingVersionDesc(UUID listingId, Pageable pageable);
}
