package com.minutemart.quickcommerce.promotion.internal.repository;

import com.minutemart.quickcommerce.promotion.internal.entity.PromotionHistory;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionHistoryAction;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromotionHistoryRepository extends JpaRepository<PromotionHistory, UUID> {

    boolean existsByPromotionIdAndAction(UUID promotionId, PromotionHistoryAction action);

    long countByPromotionId(UUID promotionId);

    List<PromotionHistory> findByPromotionIdOrderBySequenceDesc(UUID promotionId);
}
