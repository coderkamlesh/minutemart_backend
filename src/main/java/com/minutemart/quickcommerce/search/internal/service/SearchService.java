package com.minutemart.quickcommerce.search.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuCandidate;
import com.minutemart.quickcommerce.catalog.api.SkuCandidatePage;
import com.minutemart.quickcommerce.catalog.api.SkuCandidateQuery;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.customer.api.CustomerIdentityApi;
import com.minutemart.quickcommerce.inventory.api.InventoryAvailabilityApi;
import com.minutemart.quickcommerce.inventory.api.StockAvailability;
import com.minutemart.quickcommerce.pricing.api.PriceQuote;
import com.minutemart.quickcommerce.pricing.api.PricingApi;
import com.minutemart.quickcommerce.promotion.api.OfferEvaluation;
import com.minutemart.quickcommerce.promotion.api.PromotionApi;
import com.minutemart.quickcommerce.promotion.api.PromotionLine;
import com.minutemart.quickcommerce.search.internal.dto.SearchItem;
import com.minutemart.quickcommerce.search.internal.dto.SearchResponse;
import com.minutemart.quickcommerce.search.internal.dto.SearchServiceabilitySummary;
import com.minutemart.quickcommerce.search.internal.enums.SearchErrorCode;
import com.minutemart.quickcommerce.search.internal.exception.SearchException;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityDecision;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import com.minutemart.quickcommerce.store.api.StoreAssortmentApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SearchService {

    private static final int MAX_LIMIT = 50;
    private static final int CATALOG_PAGE_SIZE = 50;
    private static final int MAX_EXAMINED_CANDIDATES = 250;
    private static final int MAX_KEYWORD_LENGTH = 100;
    private static final String SUPPORTED_CURRENCY = "INR";

    private final CustomerIdentityApi identities;
    private final ServiceabilityApi serviceability;
    private final CatalogSkuApi catalog;
    private final StoreAssortmentApi assortment;
    private final InventoryAvailabilityApi availability;
    private final PricingApi pricing;
    private final PromotionApi promotions;

    public SearchResponse search(UUID accountId, UUID addressId, String keyword, String cursor, int limit) {
        validateLimit(limit);
        String normalizedKeyword = normalizeKeyword(keyword);
        UUID customerId = identities.findActiveCustomerIdByAccountId(accountId)
                .orElseThrow(() -> new SearchException(
                        HttpStatus.NOT_FOUND, SearchErrorCode.SEARCH_CUSTOMER_NOT_FOUND));
        ServiceabilityDecision decision = serviceability.resolve(customerId, addressId);
        if (decision.outcome() == ServiceabilityOutcome.INVALID_ADDRESS) {
            throw new SearchException(HttpStatus.NOT_FOUND, SearchErrorCode.SEARCH_ADDRESS_NOT_FOUND);
        }
        if (decision.outcome() != ServiceabilityOutcome.SERVICEABLE || decision.storeId() == null) {
            return emptyResponse(decision, normalizedKeyword);
        }

        UUID storeId = decision.storeId();
        Instant quoteTime = decision.decisionTime() == null ? Instant.now() : decision.decisionTime();
        List<SearchItem> items = new ArrayList<>();
        String pageCursor = cursor;
        boolean exhausted = false;
        int examined = 0;

        while (items.size() < limit && examined < MAX_EXAMINED_CANDIDATES) {
            SkuCandidatePage page = fetchCandidates(normalizedKeyword, pageCursor);
            if (page.items().isEmpty()) {
                exhausted = true;
                break;
            }
            int take = Math.min(page.items().size(), MAX_EXAMINED_CANDIDATES - examined);
            List<SkuCandidate> batch = page.items().subList(0, take);
            examined += take;

            List<SearchItem> purchasable = purchasable(storeId, batch, quoteTime);
            int appended = Math.min(limit - items.size(), purchasable.size());
            items.addAll(purchasable.subList(0, appended));
            if (appended < purchasable.size()) {
                pageCursor = cursorOf(batch, purchasable.get(appended - 1).skuId());
                exhausted = false;
                break;
            }
            pageCursor = batch.getLast().cursor();
            exhausted = take == page.items().size() && !page.hasMore();
        }

        return SearchResponse.builder()
                .serviceability(summary(decision))
                .query(normalizedKeyword)
                .quoteTime(quoteTime)
                .items(items)
                .nextCursor(exhausted ? null : pageCursor)
                .hasMore(!exhausted)
                .build();
    }

    private SkuCandidatePage fetchCandidates(String keyword, String cursor) {
        try {
            return catalog.findPublishedCandidates(new SkuCandidateQuery(keyword, cursor, CATALOG_PAGE_SIZE));
        } catch (IllegalArgumentException invalidCursor) {
            throw new SearchException(HttpStatus.BAD_REQUEST, SearchErrorCode.SEARCH_INVALID_CURSOR);
        }
    }

    private List<SearchItem> purchasable(UUID storeId, List<SkuCandidate> batch, Instant quoteTime) {
        Set<UUID> skuIds = batch.stream()
                .map(candidate -> candidate.sku().id())
                .collect(Collectors.toSet());
        Set<UUID> eligible = assortment.eligibleSkuIds(storeId, skuIds);
        if (eligible.isEmpty()) {
            return List.of();
        }
        Map<UUID, StockAvailability> stock = availability.store(storeId, eligible);
        Set<UUID> inStock = stock.values().stream()
                .filter(item -> item != null && item.availableQuantity() > 0)
                .map(StockAvailability::skuId)
                .filter(eligible::contains)
                .collect(Collectors.toSet());
        if (inStock.isEmpty()) {
            return List.of();
        }
        Map<UUID, PriceQuote> prices = pricing.findEffectivePrices(storeId, inStock, quoteTime);
        List<PromotionLine> lines = prices.values().stream()
                .filter(quote -> quote.skuId() != null && quote.amount() != null
                        && SUPPORTED_CURRENCY.equals(quote.currency()))
                .map(quote -> new PromotionLine(quote.skuId(), quote.amount(), quote.currency(), 1))
                .toList();
        Map<UUID, OfferEvaluation> offers = lines.isEmpty()
                ? Map.of()
                : promotions.evaluate(storeId, lines, quoteTime);

        List<SearchItem> results = new ArrayList<>();
        for (SkuCandidate candidate : batch) {
            SkuSnapshot sku = candidate.sku();
            StockAvailability available = stock.get(sku.id());
            PriceQuote quote = prices.get(sku.id());
            if (!eligible.contains(sku.id()) || available == null || available.availableQuantity() <= 0
                    || quote == null || !SUPPORTED_CURRENCY.equals(quote.currency())) {
                continue;
            }
            OfferEvaluation offer = offers.get(sku.id());
            results.add(SearchItem.builder()
                    .skuId(sku.id())
                    .skuName(sku.name())
                    .productName(sku.productName())
                    .imageUrl(sku.primaryImageUrl())
                    .packQuantity(sku.packQuantity())
                    .unitOfMeasure(sku.unitOfMeasure())
                    .availablePacks(available.availableQuantity())
                    .basePrice(quote.amount())
                    .discount(offer == null ? BigDecimal.ZERO : offer.discount())
                    .netPrice(offer == null ? quote.amount() : offer.net())
                    .currency(quote.currency())
                    .priceRevision(quote.revision())
                    .promotionId(offer == null ? null : offer.promotionId())
                    .promotionVersion(offer == null ? null : offer.promotionVersion())
                    .build());
        }
        return results;
    }

    private static String cursorOf(List<SkuCandidate> batch, UUID skuId) {
        return batch.stream()
                .filter(candidate -> candidate.sku().id().equals(skuId))
                .map(SkuCandidate::cursor)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Composed item is outside the examined batch."));
    }

    private static SearchResponse emptyResponse(ServiceabilityDecision decision, String keyword) {
        return SearchResponse.builder()
                .serviceability(summary(decision))
                .query(keyword)
                .quoteTime(decision.decisionTime())
                .items(List.of())
                .nextCursor(null)
                .hasMore(false)
                .build();
    }

    private static SearchServiceabilitySummary summary(ServiceabilityDecision decision) {
        return SearchServiceabilitySummary.builder()
                .outcome(decision.outcome())
                .storeId(decision.storeId())
                .postalCode(decision.postalCode())
                .coverageRevision(decision.coverageRevision())
                .build();
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new SearchException(HttpStatus.BAD_REQUEST, SearchErrorCode.SEARCH_INVALID_LIMIT);
        }
    }

    private static String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String normalized = keyword.trim();
        if (normalized.length() > MAX_KEYWORD_LENGTH) {
            throw new SearchException(HttpStatus.BAD_REQUEST, SearchErrorCode.SEARCH_INVALID_KEYWORD);
        }
        return normalized;
    }
}
