package com.minutemart.quickcommerce.pricing.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.pricing.internal.dto.EndPriceRequest;
import com.minutemart.quickcommerce.pricing.internal.dto.PricePage;
import com.minutemart.quickcommerce.pricing.internal.dto.PriceResponse;
import com.minutemart.quickcommerce.pricing.internal.dto.SchedulePriceRequest;
import com.minutemart.quickcommerce.pricing.internal.entity.SkuPrice;
import com.minutemart.quickcommerce.pricing.internal.entity.SkuPriceHistory;
import com.minutemart.quickcommerce.pricing.internal.enums.PriceHistoryAction;
import com.minutemart.quickcommerce.pricing.internal.enums.PricingErrorCode;
import com.minutemart.quickcommerce.pricing.internal.exception.PricingException;
import com.minutemart.quickcommerce.pricing.internal.repository.PriceScheduleQueries;
import com.minutemart.quickcommerce.pricing.internal.repository.PriceScopeRepository;
import com.minutemart.quickcommerce.pricing.internal.repository.SkuPriceHistoryRepository;
import com.minutemart.quickcommerce.pricing.internal.repository.SkuPriceRepository;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PricingService {
    private final PriceScopeRepository scopes;
    private final SkuPriceRepository prices;
    private final PriceScheduleQueries priceScheduleQueries;
    private final SkuPriceHistoryRepository history;
    private final CatalogSkuApi catalog;
    private final StoreOperationsApi stores;

    public PriceResponse schedule(SchedulePriceRequest request, UUID actor) {
        if (request == null || request.storeId() == null || request.skuId() == null) {
            throw invalid();
        }
        SkuPrice.validateTerms(request.amount(), request.effectiveFrom(), request.effectiveUntil());
        if (catalog.findSku(request.skuId()).isEmpty()) {
            throw new PricingException(HttpStatus.NOT_FOUND, PricingErrorCode.PRICE_SKU_NOT_FOUND);
        }
        if (!stores.exists(request.storeId())) {
            throw new PricingException(HttpStatus.NOT_FOUND, PricingErrorCode.PRICE_STORE_NOT_FOUND);
        }

        Instant now = Instant.now();
        scopes.insertIfAbsent(UUID.randomUUID(), request.storeId(), request.skuId(), now);
        var scope = scopes.findByStoreIdAndSkuIdForUpdate(request.storeId(), request.skuId())
                .orElseThrow(() -> new IllegalStateException("Price scope missing after insert."));

        var schedule = priceScheduleQueries.inspect(scope.getStoreId(), scope.getSkuId(),
                request.effectiveFrom(), request.effectiveUntil());
        if (schedule.overlapCount() > 0) {
            throw new PricingException(HttpStatus.CONFLICT, PricingErrorCode.PRICE_OVERLAP);
        }

        long nextRevision = schedule.lastRevision() + 1L;
        var price = new SkuPrice(scope.getId(), scope.getStoreId(), scope.getSkuId(), nextRevision,
                request.amount(), request.effectiveFrom(), request.effectiveUntil(), actor, now);
        var saved = prices.saveAndFlush(price);
        history.save(new SkuPriceHistory(saved, PriceHistoryAction.SCHEDULED, actor, now));
        return PriceResponse.from(saved);
    }

    public PriceResponse end(UUID id, long version, EndPriceRequest request, UUID actor) {
        if (request == null || request.effectiveUntil() == null) {
            throw invalid();
        }
        var price = prices.findByIdForUpdate(id).orElseThrow(PricingService::notFound);
        scopes.findByStoreIdAndSkuIdForUpdate(price.getStoreId(), price.getSkuId())
                .orElseThrow(() -> new IllegalStateException("Price scope missing."));
        price.requireVersion(version);
        Instant now = Instant.now();
        price.end(request.effectiveUntil(), actor, now);
        prices.flush();
        history.save(new SkuPriceHistory(price, PriceHistoryAction.ENDED, actor, now));
        return PriceResponse.from(price);
    }

    @Transactional(readOnly = true)
    public PriceResponse get(UUID id) {
        return PriceResponse.from(prices.findById(id).orElseThrow(PricingService::notFound));
    }

    @Transactional(readOnly = true)
    public PricePage list(UUID storeId, UUID skuId, int page, int size) {
        var result = prices.list(storeId, skuId, PricingPaging.request(page, size));
        return new PricePage(result.getContent().stream().map(PriceResponse::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements());
    }

    private static PricingException notFound() {
        return new PricingException(HttpStatus.NOT_FOUND, PricingErrorCode.PRICE_NOT_FOUND);
    }

    private static PricingException invalid() {
        return new PricingException(HttpStatus.BAD_REQUEST, PricingErrorCode.PRICE_INVALID);
    }
}
