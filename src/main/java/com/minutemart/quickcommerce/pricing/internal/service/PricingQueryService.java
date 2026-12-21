package com.minutemart.quickcommerce.pricing.internal.service;

import com.minutemart.quickcommerce.pricing.api.PriceQuote;
import com.minutemart.quickcommerce.pricing.api.PricingApi;
import com.minutemart.quickcommerce.pricing.internal.repository.SkuPriceRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PricingQueryService implements PricingApi {
    private final SkuPriceRepository prices;

    @Override
    public Map<UUID, PriceQuote> findEffectivePrices(UUID storeId, Set<UUID> skuIds, Instant asOf) {
        if (storeId == null || asOf == null || skuIds == null || skuIds.isEmpty()) {
            return Map.of();
        }
        Set<UUID> requested = skuIds.stream().filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
        if (requested.isEmpty()) {
            return Map.of();
        }
        Map<UUID, PriceQuote> quotes = new HashMap<>();
        for (var price : prices.findEffective(storeId, requested, asOf)) {
            var quote = PriceQuote.builder()
                    .priceId(price.getId())
                    .storeId(price.getStoreId())
                    .skuId(price.getSkuId())
                    .amount(price.getAmount())
                    .currency(price.getCurrency())
                    .effectiveFrom(price.getEffectiveFrom())
                    .effectiveUntil(price.getEffectiveUntil())
                    .revision(price.getRevision())
                    .build();
            quotes.merge(price.getSkuId(), quote,
                    (first, second) -> first.revision() >= second.revision() ? first : second);
        }
        return Map.copyOf(quotes);
    }
}
