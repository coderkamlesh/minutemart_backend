package com.minutemart.quickcommerce.pricing.internal.repository;

import com.minutemart.quickcommerce.pricing.internal.entity.SkuPriceHistory;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkuPriceHistoryRepository extends JpaRepository<SkuPriceHistory, UUID> {
}
