package com.minutemart.quickcommerce.search.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuCandidate;
import com.minutemart.quickcommerce.catalog.api.SkuCandidatePage;
import com.minutemart.quickcommerce.catalog.api.SkuCandidateQuery;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.customer.api.CustomerIdentityApi;
import com.minutemart.quickcommerce.inventory.api.InventoryAvailabilityApi;
import com.minutemart.quickcommerce.inventory.api.StockAvailability;
import com.minutemart.quickcommerce.pricing.api.PriceQuote;
import com.minutemart.quickcommerce.pricing.api.PricingApi;
import com.minutemart.quickcommerce.promotion.api.OfferEvaluation;
import com.minutemart.quickcommerce.promotion.api.OfferOutcome;
import com.minutemart.quickcommerce.promotion.api.PromotionApi;
import com.minutemart.quickcommerce.promotion.api.PromotionLine;
import com.minutemart.quickcommerce.search.internal.dto.SearchItem;
import com.minutemart.quickcommerce.search.internal.dto.SearchResponse;
import com.minutemart.quickcommerce.search.internal.enums.SearchErrorCode;
import com.minutemart.quickcommerce.search.internal.exception.SearchException;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityDecision;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import com.minutemart.quickcommerce.store.api.StoreAssortmentApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

class SearchServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

    private CustomerIdentityApi identities;
    private ServiceabilityApi serviceability;
    private CatalogSkuApi catalog;
    private StoreAssortmentApi assortment;
    private InventoryAvailabilityApi availability;
    private PricingApi pricing;
    private PromotionApi promotions;
    private SearchService service;

    private final UUID accountId = UUID.randomUUID();
    private final UUID customerId = UUID.randomUUID();
    private final UUID addressId = UUID.randomUUID();
    private final UUID storeId = UUID.randomUUID();
    private final Set<UUID> listed = new HashSet<>();
    private final Map<UUID, Long> stock = new HashMap<>();
    private final Map<UUID, PriceQuote> quotes = new HashMap<>();

    @BeforeEach
    void setUp() {
        identities = mock(CustomerIdentityApi.class);
        serviceability = mock(ServiceabilityApi.class);
        catalog = mock(CatalogSkuApi.class);
        assortment = mock(StoreAssortmentApi.class);
        availability = mock(InventoryAvailabilityApi.class);
        pricing = mock(PricingApi.class);
        promotions = mock(PromotionApi.class);
        service = new SearchService(
                identities, serviceability, catalog, assortment, availability, pricing, promotions);

        when(identities.findActiveCustomerIdByAccountId(accountId)).thenReturn(Optional.of(customerId));
        when(serviceability.resolve(customerId, addressId))
                .thenReturn(decision(ServiceabilityOutcome.SERVICEABLE, storeId));
        when(assortment.eligibleSkuIds(eq(storeId), anySet())).thenAnswer(invocation -> {
            Set<UUID> ids = invocation.getArgument(1);
            return ids.stream().filter(listed::contains).collect(Collectors.toSet());
        });
        when(availability.store(eq(storeId), anySet())).thenAnswer(invocation -> {
            Set<UUID> ids = invocation.getArgument(1);
            return ids.stream().collect(Collectors.toMap(
                    id -> id, id -> new StockAvailability(id, stock.getOrDefault(id, 0L))));
        });
        when(pricing.findEffectivePrices(eq(storeId), anySet(), any(Instant.class))).thenAnswer(invocation -> {
            Set<UUID> ids = invocation.getArgument(1);
            return ids.stream().filter(quotes::containsKey)
                    .collect(Collectors.toMap(id -> id, quotes::get));
        });
        when(promotions.evaluate(eq(storeId), anyList(), any(Instant.class))).thenAnswer(invocation -> {
            List<PromotionLine> lines = invocation.getArgument(1);
            Map<UUID, OfferEvaluation> result = new HashMap<>();
            for (PromotionLine line : lines) {
                result.put(line.skuId(), OfferEvaluation.builder()
                        .skuId(line.skuId())
                        .base(line.unitPrice())
                        .discount(BigDecimal.ZERO)
                        .net(line.unitPrice())
                        .currency("INR")
                        .reason(OfferOutcome.NO_ELIGIBLE_PROMOTION)
                        .build());
            }
            return result;
        });
    }

    @Test
    void sparsePagesAdvanceByLastExaminedCandidateWithoutSkipping() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        UUID fourth = UUID.randomUUID();
        Map<String, SkuCandidatePage> pages = new HashMap<>();
        pages.put(null, new SkuCandidatePage(List.of(
                candidate(first, "after-1"), candidate(second, "after-2")), true));
        pages.put("after-2", new SkuCandidatePage(List.of(
                candidate(third, "after-3"), candidate(fourth, "after-4")), false));
        pages.put("after-3", new SkuCandidatePage(List.of(candidate(fourth, "after-4")), false));
        catalogPages(pages);
        listed.addAll(Set.of(third, fourth));
        stock.put(third, 4L);
        stock.put(fourth, 2L);
        quotes.put(third, quote(third, "30.00"));
        quotes.put(fourth, quote(fourth, "40.00"));

        SearchResponse firstPage = service.search(accountId, addressId, null, null, 1);

        assertThat(firstPage.items()).extracting(SearchItem::skuId).containsExactly(third);
        assertThat(firstPage.nextCursor()).isEqualTo("after-3");
        assertThat(firstPage.hasMore()).isTrue();
        assertThat(firstPage.serviceability().storeId()).isEqualTo(storeId);
        assertThat(firstPage.quoteTime()).isEqualTo(NOW);

        ArgumentCaptor<SkuCandidateQuery> queries = ArgumentCaptor.forClass(SkuCandidateQuery.class);
        verify(catalog, times(2)).findPublishedCandidates(queries.capture());
        assertThat(queries.getAllValues().get(1).cursor()).isEqualTo("after-2");

        SearchResponse secondPage = service.search(accountId, addressId, null, firstPage.nextCursor(), 1);

        assertThat(secondPage.items()).extracting(SearchItem::skuId).containsExactly(fourth);
        assertThat(secondPage.nextCursor()).isNull();
        assertThat(secondPage.hasMore()).isFalse();
    }

    @Test
    void uncoveredAddressReturnsOutcomeAndNoResults() {
        when(serviceability.resolve(customerId, addressId))
                .thenReturn(decision(ServiceabilityOutcome.UNCOVERED, null));

        SearchResponse response = service.search(accountId, addressId, " milk ", null, 20);

        assertThat(response.serviceability().outcome()).isEqualTo(ServiceabilityOutcome.UNCOVERED);
        assertThat(response.serviceability().storeId()).isNull();
        assertThat(response.query()).isEqualTo("milk");
        assertThat(response.items()).isEmpty();
        assertThat(response.nextCursor()).isNull();
        assertThat(response.hasMore()).isFalse();
        verifyNoInteractions(catalog);
    }

    @Test
    void foreignOrMissingAddressIsNotFound() {
        when(serviceability.resolve(customerId, addressId))
                .thenReturn(decision(ServiceabilityOutcome.INVALID_ADDRESS, null));

        assertThatThrownBy(() -> service.search(accountId, addressId, null, null, 20))
                .isInstanceOfSatisfying(SearchException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getCode()).isEqualTo(SearchErrorCode.SEARCH_ADDRESS_NOT_FOUND);
                });
    }

    @Test
    void unknownCustomerIsRejectedBeforeResolvingTheAddress() {
        when(identities.findActiveCustomerIdByAccountId(accountId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.search(accountId, addressId, null, null, 20))
                .isInstanceOfSatisfying(SearchException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(SearchErrorCode.SEARCH_CUSTOMER_NOT_FOUND));
        verifyNoInteractions(serviceability);
    }

    @Test
    void invalidLimitAndKeywordAreRejected() {
        assertThatThrownBy(() -> service.search(accountId, addressId, null, null, 0))
                .isInstanceOfSatisfying(SearchException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(SearchErrorCode.SEARCH_INVALID_LIMIT));
        assertThatThrownBy(() -> service.search(accountId, addressId, "x".repeat(101), null, 20))
                .isInstanceOfSatisfying(SearchException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(SearchErrorCode.SEARCH_INVALID_KEYWORD));
    }

    @Test
    void catalogCursorFailureBecomesInvalidCursor() {
        when(catalog.findPublishedCandidates(any()))
                .thenThrow(new IllegalArgumentException("bad cursor"));

        assertThatThrownBy(() -> service.search(accountId, addressId, null, "bad", 20))
                .isInstanceOfSatisfying(SearchException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(SearchErrorCode.SEARCH_INVALID_CURSOR));
    }

    @Test
    void hidesUnlistedUnstockedAndUnpricedCandidatesAndAppliesBestOffer() {
        UUID unlisted = UUID.randomUUID();
        UUID withoutStock = UUID.randomUUID();
        UUID withoutPrice = UUID.randomUUID();
        UUID purchasable = UUID.randomUUID();
        catalogPages(pageAfter(null, new SkuCandidatePage(List.of(
                candidate(unlisted, "after-1"), candidate(withoutStock, "after-2"),
                candidate(withoutPrice, "after-3"), candidate(purchasable, "after-4")), false)));
        listed.addAll(Set.of(withoutStock, withoutPrice, purchasable));
        stock.put(withoutStock, 0L);
        stock.put(withoutPrice, 5L);
        stock.put(purchasable, 3L);
        quotes.put(purchasable, quote(purchasable, "27.00"));
        UUID promotionId = UUID.randomUUID();
        when(promotions.evaluate(eq(storeId), anyList(), any(Instant.class))).thenReturn(Map.of(
                purchasable, OfferEvaluation.builder()
                        .skuId(purchasable)
                        .base(new BigDecimal("27.00"))
                        .discount(new BigDecimal("2.00"))
                        .net(new BigDecimal("25.00"))
                        .currency("INR")
                        .promotionId(promotionId)
                        .promotionVersion(1L)
                        .reason(OfferOutcome.APPLIED)
                        .build()));

        SearchResponse response = service.search(accountId, addressId, null, null, 20);

        assertThat(response.items()).hasSize(1);
        SearchItem item = response.items().getFirst();
        assertThat(item.skuId()).isEqualTo(purchasable);
        assertThat(item.availablePacks()).isEqualTo(3L);
        assertThat(item.basePrice()).isEqualByComparingTo("27.00");
        assertThat(item.discount()).isEqualByComparingTo("2.00");
        assertThat(item.netPrice()).isEqualByComparingTo("25.00");
        assertThat(item.promotionId()).isEqualTo(promotionId);
        assertThat(item.promotionVersion()).isEqualTo(1L);
        assertThat(item.currency()).isEqualTo("INR");
    }

    @Test
    void exhaustedCandidatesReturnNoCursor() {
        UUID id = UUID.randomUUID();
        catalogPages(pageAfter(null, new SkuCandidatePage(
                List.of(candidate(id, "after-1")), false)));

        SearchResponse response = service.search(accountId, addressId, null, null, 20);

        assertThat(response.items()).isEmpty();
        assertThat(response.nextCursor()).isNull();
        assertThat(response.hasMore()).isFalse();
    }

    private static Map<String, SkuCandidatePage> pageAfter(String cursor, SkuCandidatePage page) {
        Map<String, SkuCandidatePage> pages = new HashMap<>();
        pages.put(cursor, page);
        return pages;
    }

    private void catalogPages(Map<String, SkuCandidatePage> pages) {
        when(catalog.findPublishedCandidates(any(SkuCandidateQuery.class))).thenAnswer(invocation ->
                pages.getOrDefault(invocation.<SkuCandidateQuery>getArgument(0).cursor(),
                        new SkuCandidatePage(List.of(), false)));
    }

    private ServiceabilityDecision decision(ServiceabilityOutcome outcome, UUID store) {
        return ServiceabilityDecision.builder()
                .outcome(outcome)
                .addressId(addressId)
                .countryCode("IN")
                .postalCode("380015")
                .storeId(store)
                .coverageRevision(3L)
                .decisionTime(NOW)
                .build();
    }

    private static SkuCandidate candidate(UUID skuId, String cursor) {
        return new SkuCandidate(sku(skuId), cursor);
    }

    private static SkuSnapshot sku(UUID skuId) {
        return SkuSnapshot.builder()
                .id(skuId)
                .productName("Product " + skuId)
                .name("SKU " + skuId)
                .packQuantity(BigDecimal.ONE)
                .unitOfMeasure(UnitOfMeasure.PIECE)
                .storageType(StorageType.AMBIENT)
                .status(SkuStatus.ACTIVE)
                .build();
    }

    private PriceQuote quote(UUID skuId, String amount) {
        return PriceQuote.builder()
                .priceId(UUID.randomUUID())
                .storeId(storeId)
                .skuId(skuId)
                .amount(new BigDecimal(amount))
                .currency("INR")
                .revision(1L)
                .build();
    }
}
