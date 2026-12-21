package com.minutemart.quickcommerce.cart.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.cart.api.CartCheckout;
import com.minutemart.quickcommerce.cart.api.CartInvalidReason;
import com.minutemart.quickcommerce.cart.internal.dto.CartResponse;
import com.minutemart.quickcommerce.cart.internal.entity.Cart;
import com.minutemart.quickcommerce.cart.internal.entity.CartItem;
import com.minutemart.quickcommerce.cart.internal.repository.CartItemRepository;
import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.customer.api.CustomerAddressApi;
import com.minutemart.quickcommerce.customer.api.CustomerAddressSnapshot;
import com.minutemart.quickcommerce.inventory.api.InventoryAvailabilityApi;
import com.minutemart.quickcommerce.inventory.api.StockAvailability;
import com.minutemart.quickcommerce.pricing.api.PriceQuote;
import com.minutemart.quickcommerce.pricing.api.PricingApi;
import com.minutemart.quickcommerce.promotion.api.OfferEvaluation;
import com.minutemart.quickcommerce.promotion.api.OfferOutcome;
import com.minutemart.quickcommerce.promotion.api.PromotionApi;
import com.minutemart.quickcommerce.promotion.api.PromotionLine;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityDecision;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import com.minutemart.quickcommerce.store.api.StoreAssortmentApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CartQuoteServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

    private CustomerAddressApi addresses;
    private ServiceabilityApi serviceability;
    private CatalogSkuApi catalog;
    private StoreAssortmentApi assortment;
    private InventoryAvailabilityApi availability;
    private PricingApi pricing;
    private PromotionApi promotions;
    private CartItemRepository items;
    private CartQuoteService service;

    private final UUID customerId = UUID.randomUUID();
    private final UUID addressId = UUID.randomUUID();
    private final UUID storeId = UUID.randomUUID();
    private final UUID otherStoreId = UUID.randomUUID();
    private final UUID cartId = UUID.randomUUID();
    private final UUID sku1 = UUID.randomUUID();
    private final UUID sku2 = UUID.randomUUID();
    private final UUID priceId1 = UUID.randomUUID();
    private final UUID priceId2 = UUID.randomUUID();
    private final UUID promotionId = UUID.randomUUID();

    private Cart cart;
    private CartItem item1;
    private CartItem item2;

    @BeforeEach
    void setUp() {
        addresses = mock(CustomerAddressApi.class);
        serviceability = mock(ServiceabilityApi.class);
        catalog = mock(CatalogSkuApi.class);
        assortment = mock(StoreAssortmentApi.class);
        availability = mock(InventoryAvailabilityApi.class);
        pricing = mock(PricingApi.class);
        promotions = mock(PromotionApi.class);
        items = mock(CartItemRepository.class);
        service = new CartQuoteService(
                addresses, serviceability, catalog, assortment, availability, pricing, promotions, items);

        cart = new Cart(customerId, addressId, storeId, NOW);
        ReflectionTestUtils.setField(cart, "id", cartId);
        ReflectionTestUtils.setField(cart, "version", 3L);
        item1 = new CartItem(cartId, sku1, 2, NOW);
        item2 = new CartItem(cartId, sku2, 1, NOW);

        when(items.findAllByCartIdOrderByAddedAtAscSkuIdAsc(cartId)).thenReturn(List.of(item1, item2));
        when(serviceability.resolve(customerId, addressId)).thenReturn(decision(
                ServiceabilityOutcome.SERVICEABLE, storeId, 7L));
        when(addresses.findAddress(customerId, addressId)).thenReturn(Optional.of(address("Ravi")));
        when(catalog.findSkusByIds(anySet())).thenReturn(Map.of(
                sku1, sku(sku1, "Milk 500ml", "Milk"),
                sku2, sku(sku2, "Bread", "Bakery")));
        when(assortment.eligibleSkuIds(eq(storeId), anySet())).thenReturn(Set.of(sku1, sku2));
        when(availability.store(eq(storeId), anySet())).thenReturn(Map.of(
                sku1, new StockAvailability(sku1, 10L),
                sku2, new StockAvailability(sku2, 5L)));
        when(pricing.findEffectivePrices(eq(storeId), anySet(), any(Instant.class))).thenReturn(Map.of(
                sku1, price(sku1, priceId1, "50.00", 4L),
                sku2, price(sku2, priceId2, "20.00", 2L)));
        when(promotions.evaluate(eq(storeId), anyList(), any(Instant.class))).thenAnswer(invocation -> {
            List<PromotionLine> lines = invocation.getArgument(1);
            Map<UUID, OfferEvaluation> result = new HashMap<>();
            for (PromotionLine line : lines) {
                BigDecimal base = line.unitPrice().multiply(BigDecimal.valueOf(line.quantity()));
                if (line.skuId().equals(sku1)) {
                    result.put(sku1, OfferEvaluation.builder()
                            .skuId(sku1)
                            .base(base)
                            .discount(new BigDecimal("10.00"))
                            .net(base.subtract(new BigDecimal("10.00")))
                            .currency("INR")
                            .promotionId(promotionId)
                            .promotionVersion(2L)
                            .reason(OfferOutcome.APPLIED)
                            .build());
                } else {
                    result.put(sku2, OfferEvaluation.builder()
                            .skuId(sku2)
                            .base(base)
                            .discount(new BigDecimal("0.00"))
                            .net(base)
                            .currency("INR")
                            .reason(OfferOutcome.NO_ELIGIBLE_PROMOTION)
                            .build());
                }
            }
            return result;
        });
    }

    @Test
    void validQuoteComputesTotalsAndLineAmounts() {
        CartResponse response = service.quote(cart, customerId, NOW);

        assertThat(response.cartId()).isEqualTo(cartId);
        assertThat(response.revision()).isEqualTo(3L);
        assertThat(response.valid()).isTrue();
        assertThat(response.invalidReasons()).isEmpty();
        assertThat(response.quoteTime()).isEqualTo(NOW);
        assertThat(response.currency()).isEqualTo("INR");
        assertThat(response.serviceability().coverageRevision()).isEqualTo(7L);
        assertThat(response.lines()).hasSize(2);
        assertThat(response.subtotal()).isEqualByComparingTo("120.00");
        assertThat(response.discountTotal()).isEqualByComparingTo("10.00");
        assertThat(response.deliveryFee()).isEqualByComparingTo("0.00");
        assertThat(response.handlingFee()).isEqualByComparingTo("0.00");
        assertThat(response.total()).isEqualByComparingTo("110.00");
        assertThat(response.fingerprint()).hasSize(64);

        var first = response.lines().get(0);
        assertThat(first.skuId()).isEqualTo(sku1);
        assertThat(first.quantity()).isEqualTo(2);
        assertThat(first.valid()).isTrue();
        assertThat(first.basePrice()).isEqualByComparingTo("50.00");
        assertThat(first.baseAmount()).isEqualByComparingTo("100.00");
        assertThat(first.discount()).isEqualByComparingTo("10.00");
        assertThat(first.netAmount()).isEqualByComparingTo("90.00");
        assertThat(first.priceRevision()).isEqualTo(4L);
        assertThat(first.promotionId()).isEqualTo(promotionId);
        assertThat(first.promotionVersion()).isEqualTo(2L);

        var second = response.lines().get(1);
        assertThat(second.skuId()).isEqualTo(sku2);
        assertThat(second.baseAmount()).isEqualByComparingTo("20.00");
        assertThat(second.discount()).isEqualByComparingTo("0.00");
        assertThat(second.netAmount()).isEqualByComparingTo("20.00");
        assertThat(second.promotionId()).isNull();

        verify(promotions).evaluate(eq(storeId), argThat(lines -> lines.size() == 2
                && lines.stream().anyMatch(line -> line.skuId().equals(sku1) && line.quantity() == 2)
                && lines.stream().anyMatch(line -> line.skuId().equals(sku2) && line.quantity() == 1)), eq(NOW));
    }

    @Test
    void invalidLinesStayVisibleWithReasonsAndBlockCheckout() {
        when(items.findAllByCartIdOrderByAddedAtAscSkuIdAsc(cartId)).thenReturn(List.of(item1));
        when(assortment.eligibleSkuIds(eq(storeId), anySet())).thenReturn(Set.of());
        when(availability.store(eq(storeId), anySet()))
                .thenReturn(Map.of(sku1, new StockAvailability(sku1, 0L)));
        when(pricing.findEffectivePrices(eq(storeId), anySet(), any(Instant.class))).thenReturn(Map.of());

        CartResponse response = service.quote(cart, customerId, NOW);

        assertThat(response.valid()).isFalse();
        assertThat(response.lines()).hasSize(1);
        var line = response.lines().get(0);
        assertThat(line.valid()).isFalse();
        assertThat(line.invalidReasons()).containsExactly(
                CartInvalidReason.SKU_UNAVAILABLE,
                CartInvalidReason.OUT_OF_STOCK,
                CartInvalidReason.PRICE_UNAVAILABLE);
        assertThat(line.availablePacks()).isZero();
        assertThat(line.basePrice()).isNull();
        assertThat(line.netAmount()).isNull();
        assertThat(response.subtotal()).isEqualByComparingTo("0.00");
        assertThat(response.total()).isEqualByComparingTo("0.00");
        assertThat(response.fingerprint()).hasSize(64);
    }

    @Test
    void storeChangeAndUnserviceableAddressAreCartLevelReasons() {
        when(serviceability.resolve(customerId, addressId)).thenReturn(decision(
                ServiceabilityOutcome.SERVICEABLE, otherStoreId, 8L));
        CartResponse changed = service.quote(cart, customerId, NOW);
        assertThat(changed.valid()).isFalse();
        assertThat(changed.invalidReasons()).containsExactly(CartInvalidReason.STORE_CHANGED);
        assertThat(changed.serviceability().storeId()).isEqualTo(otherStoreId);

        when(serviceability.resolve(customerId, addressId)).thenReturn(decision(
                ServiceabilityOutcome.UNCOVERED, null, 8L));
        CartResponse uncovered = service.quote(cart, customerId, NOW);
        assertThat(uncovered.valid()).isFalse();
        assertThat(uncovered.invalidReasons()).containsExactly(CartInvalidReason.ADDRESS_UNSERVICEABLE);
        assertThat(uncovered.serviceability().outcome()).isEqualTo(ServiceabilityOutcome.UNCOVERED);
    }

    @Test
    void emptyCartReturnsZeroQuoteWithReasons() {
        CartResponse response = service.quote(null, customerId, NOW);

        assertThat(response.cartId()).isNull();
        assertThat(response.revision()).isZero();
        assertThat(response.valid()).isFalse();
        assertThat(response.invalidReasons()).containsExactly(
                CartInvalidReason.ADDRESS_REQUIRED, CartInvalidReason.EMPTY_CART);
        assertThat(response.lines()).isEmpty();
        assertThat(response.subtotal()).isEqualByComparingTo("0.00");
        assertThat(response.total()).isEqualByComparingTo("0.00");
        assertThat(response.fingerprint()).hasSize(64);
    }

    @Test
    void fingerprintIgnoresQuoteTimeButTracksPriceAndAddressChanges() {
        String first = service.quote(cart, customerId, NOW).fingerprint();
        String later = service.quote(cart, customerId, NOW.plusSeconds(300)).fingerprint();
        assertThat(later).isEqualTo(first);

        when(pricing.findEffectivePrices(eq(storeId), anySet(), any(Instant.class))).thenReturn(Map.of(
                sku1, price(sku1, priceId1, "50.00", 5L),
                sku2, price(sku2, priceId2, "20.00", 2L)));
        String repriced = service.quote(cart, customerId, NOW).fingerprint();
        assertThat(repriced).isNotEqualTo(first);

        when(addresses.findAddress(customerId, addressId)).thenReturn(Optional.of(address("Ravi Kumar")));
        String moved = service.quote(cart, customerId, NOW).fingerprint();
        assertThat(moved).isNotEqualTo(repriced);
    }

    @Test
    void checkoutSnapshotCarriesAddressLinesAndTotals() {
        CartCheckout checkout = service.checkout(cart, customerId, NOW);

        assertThat(checkout.cartId()).isEqualTo(cartId);
        assertThat(checkout.revision()).isEqualTo(3L);
        assertThat(checkout.valid()).isTrue();
        assertThat(checkout.address().recipientName()).isEqualTo("Ravi");
        assertThat(checkout.address().postalCode()).isEqualTo("380015");
        assertThat(checkout.lines()).hasSize(2);
        assertThat(checkout.lines().get(0).skuId()).isEqualTo(sku1);
        assertThat(checkout.lines().get(0).netAmount()).isEqualByComparingTo("90.00");
        assertThat(checkout.total()).isEqualByComparingTo("110.00");
        assertThat(checkout.coverageRevision()).isEqualTo(7L);
        assertThat(checkout.fingerprint()).isEqualTo(service.quote(cart, customerId, NOW).fingerprint());
    }

    private static ServiceabilityDecision decision(ServiceabilityOutcome outcome, UUID storeId, long revision) {
        return ServiceabilityDecision.builder()
                .outcome(outcome)
                .addressId(UUID.randomUUID())
                .countryCode("IN")
                .postalCode("380015")
                .storeId(storeId)
                .coverageRevision(revision)
                .decisionTime(NOW)
                .build();
    }

    private CustomerAddressSnapshot address(String recipientName) {
        return new CustomerAddressSnapshot(
                addressId, customerId, null, null, recipientName, "9999999999",
                "Line 1", null, null, "Ahmedabad", "Gujarat", "380015", "IN",
                null, null, null, true);
    }

    private static SkuSnapshot sku(UUID id, String name, String productName) {
        return SkuSnapshot.builder()
                .id(id)
                .name(name)
                .productName(productName)
                .packQuantity(BigDecimal.ONE)
                .unitOfMeasure(UnitOfMeasure.PIECE)
                .status(SkuStatus.ACTIVE)
                .primaryImageUrl("/image.png")
                .build();
    }

    private PriceQuote price(UUID skuId, UUID priceId, String amount, long revision) {
        return PriceQuote.builder()
                .priceId(priceId)
                .storeId(storeId)
                .skuId(skuId)
                .amount(new BigDecimal(amount))
                .currency("INR")
                .effectiveFrom(NOW.minusSeconds(60))
                .revision(revision)
                .build();
    }
}
