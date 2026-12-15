package com.minutemart.quickcommerce.promotion.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.promotion.internal.dto.EndPromotionRequest;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionHistoryResponse;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionPage;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionResponse;
import com.minutemart.quickcommerce.promotion.internal.dto.SchedulePromotionRequest;
import com.minutemart.quickcommerce.promotion.internal.entity.Promotion;
import com.minutemart.quickcommerce.promotion.internal.entity.PromotionHistory;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionErrorCode;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionHistoryAction;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import com.minutemart.quickcommerce.promotion.internal.exception.PromotionException;
import com.minutemart.quickcommerce.promotion.internal.repository.PromotionHistoryRepository;
import com.minutemart.quickcommerce.promotion.internal.repository.PromotionRepository;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PromotionService {
    private final PromotionRepository promotions;
    private final PromotionHistoryRepository histories;
    private final CatalogSkuApi catalog;
    private final StoreOperationsApi stores;

    public PromotionResponse schedule(SchedulePromotionRequest request, UUID actor) {
        if (request == null) {
            throw invalid();
        }
        Promotion.validateDetails(request.name(), request.discountType(), request.discountValue(),
                request.maxDiscount(), request.effectiveFrom(), request.effectiveUntil());
        if (request.storeId() == null || request.skuId() == null) {
            throw invalid();
        }
        if (catalog.findSku(request.skuId()).isEmpty()) {
            throw new PromotionException(HttpStatus.NOT_FOUND, PromotionErrorCode.PROMOTION_SKU_NOT_FOUND);
        }
        if (!stores.exists(request.storeId())) {
            throw new PromotionException(HttpStatus.NOT_FOUND, PromotionErrorCode.PROMOTION_STORE_NOT_FOUND);
        }

        Instant now = Instant.now();
        var promotion = new Promotion(request.storeId(), request.skuId(), request.name(), request.discountType(),
                request.discountValue(), request.maxDiscount(), request.effectiveFrom(), request.effectiveUntil(),
                actor, now);
        var saved = promotions.saveAndFlush(promotion);
        histories.save(new PromotionHistory(saved, PromotionHistoryAction.SCHEDULED, 1L, actor, now));
        return PromotionResponse.from(saved);
    }

    public PromotionResponse end(UUID id, long version, EndPromotionRequest request, UUID actor) {
        if (request == null || request.effectiveUntil() == null) {
            throw invalid();
        }
        var promotion = promotions.findByIdForUpdate(id).orElseThrow(PromotionService::notFound);
        promotion.requireVersion(version);
        if (histories.existsByPromotionIdAndAction(id, PromotionHistoryAction.ENDED)) {
            throw new PromotionException(HttpStatus.CONFLICT, PromotionErrorCode.PROMOTION_END_CONFLICT);
        }
        Instant now = Instant.now();
        promotion.end(request.effectiveUntil(), actor, now);
        promotions.flush();
        histories.save(new PromotionHistory(promotion, PromotionHistoryAction.ENDED,
                histories.countByPromotionId(id) + 1L, actor, now));
        return PromotionResponse.from(promotion);
    }

    public PromotionResponse disable(UUID id, long version, UUID actor) {
        var promotion = promotions.findByIdForUpdate(id).orElseThrow(PromotionService::notFound);
        promotion.requireVersion(version);
        Instant now = Instant.now();
        promotion.disable(actor, now);
        promotions.flush();
        histories.save(new PromotionHistory(promotion, PromotionHistoryAction.DISABLED,
                histories.countByPromotionId(id) + 1L, actor, now));
        return PromotionResponse.from(promotion);
    }

    @Transactional(readOnly = true)
    public PromotionResponse get(UUID id) {
        return PromotionResponse.from(promotions.findById(id).orElseThrow(PromotionService::notFound));
    }

    @Transactional(readOnly = true)
    public PromotionPage list(UUID storeId, UUID skuId, PromotionStatus status, int page, int size) {
        var result = promotions.list(storeId, skuId, status, PromotionPaging.request(page, size));
        return new PromotionPage(result.getContent().stream().map(PromotionResponse::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public List<PromotionHistoryResponse> history(UUID id) {
        if (!promotions.existsById(id)) {
            throw notFound();
        }
        return histories.findByPromotionIdOrderBySequenceDesc(id).stream()
                .map(PromotionHistoryResponse::from)
                .toList();
    }

    private static PromotionException notFound() {
        return new PromotionException(HttpStatus.NOT_FOUND, PromotionErrorCode.PROMOTION_NOT_FOUND);
    }

    private static PromotionException invalid() {
        return new PromotionException(HttpStatus.BAD_REQUEST, PromotionErrorCode.PROMOTION_INVALID);
    }
}
