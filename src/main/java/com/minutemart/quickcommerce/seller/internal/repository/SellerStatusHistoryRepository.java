package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.SellerStatusHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerStatusHistoryRepository extends JpaRepository<SellerStatusHistory, UUID> {
    List<SellerStatusHistory> findBySellerIdOrderBySellerVersionDesc(UUID sellerId);
}
