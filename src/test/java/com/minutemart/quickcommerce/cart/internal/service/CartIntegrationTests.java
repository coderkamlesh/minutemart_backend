package com.minutemart.quickcommerce.cart.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;

import com.minutemart.quickcommerce.cart.api.CartApi;
import com.minutemart.quickcommerce.cart.api.CartCheckout;
import com.minutemart.quickcommerce.cart.api.CartInvalidReason;
import com.minutemart.quickcommerce.cart.internal.dto.AddCartItemRequest;
import com.minutemart.quickcommerce.cart.internal.dto.CartResponse;
import com.minutemart.quickcommerce.cart.internal.dto.SetCartAddressRequest;
import com.minutemart.quickcommerce.cart.internal.dto.SetCartItemRequest;
import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.cart.internal.exception.CartException;
import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.customer.api.CustomerAddressApi;
import com.minutemart.quickcommerce.customer.api.CustomerAddressSnapshot;
import com.minutemart.quickcommerce.customer.api.CustomerIdentityApi;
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
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@ActiveProfiles("dev")
class CartIntegrationTests {
    @Autowired private CartService cartService;
    @Autowired private CartApi cartApi;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoSpyBean private CustomerIdentityApi identities;
    @MockitoSpyBean private CustomerAddressApi addresses;
    @MockitoSpyBean private ServiceabilityApi serviceability;
    @MockitoSpyBean private CatalogSkuApi catalog;
    @MockitoSpyBean private StoreAssortmentApi assortment;
    @MockitoSpyBean private InventoryAvailabilityApi availability;
    @MockitoSpyBean private PricingApi pricing;
    @MockitoSpyBean private PromotionApi promotions;

    private final UUID accountId = UUID.randomUUID();
    private final UUID customerId = UUID.randomUUID();
    private final UUID addressId = UUID.randomUUID();
    private final UUID storeId = UUID.randomUUID();
    private final UUID otherStoreId = UUID.randomUUID();
    private final UUID sku1 = UUID.randomUUID();
    private final UUID sku2 = UUID.randomUUID();
    private final UUID priceId1 = UUID.randomUUID();
    private final UUID priceId2 = UUID.randomUUID();
    private final Map<UUID, SkuSnapshot> skus = new HashMap<>();
    private final Map<UUID, PriceQuote> priceQuotes = new HashMap<>();

    @BeforeEach
    void references() {
        skus.put(sku1, sku(sku1, "Milk 500ml", "Milk"));
        skus.put(sku2, sku(sku2, "Bread", "Bakery"));
        priceQuotes.put(sku1, price(sku1, priceId1, "50.00", 1L));
        priceQuotes.put(sku2, price(sku2, priceId2, "20.00", 1L));

        doReturn(Optional.of(customerId)).when(identities).findActiveCustomerIdByAccountId(accountId);
        doReturn(Optional.of(address())).when(addresses).findAddress(customerId, addressId);
        doReturn(decision(ServiceabilityOutcome.SERVICEABLE, storeId, 1L))
                .when(serviceability).resolve(customerId, addressId);
        doReturn(Optional.of(skus.get(sku1))).when(catalog).findSku(sku1);
        doReturn(Optional.of(skus.get(sku2))).when(catalog).findSku(sku2);
        doAnswer(invocation -> {
            Set<UUID> ids = invocation.getArgument(0);
            Map<UUID, SkuSnapshot> result = new HashMap<>();
            for (UUID id : ids) {
                if (skus.containsKey(id)) {
                    result.put(id, skus.get(id));
                }
            }
            return result;
        }).when(catalog).findSkusByIds(anySet());
        doAnswer(invocation -> {
            Set<UUID> ids = invocation.getArgument(1);
            return Set.copyOf(ids);
        }).when(assortment).eligibleSkuIds(eq(storeId), anySet());
        doAnswer(invocation -> {
            Set<UUID> ids = invocation.getArgument(1);
            Map<UUID, StockAvailability> result = new HashMap<>();
            for (UUID id : ids) {
                result.put(id, new StockAvailability(id, 10L));
            }
            return result;
        }).when(availability).store(eq(storeId), anySet());
        doAnswer(invocation -> {
            Set<UUID> ids = invocation.getArgument(1);
            Map<UUID, PriceQuote> result = new HashMap<>();
            for (UUID id : ids) {
                if (priceQuotes.containsKey(id)) {
                    result.put(id, priceQuotes.get(id));
                }
            }
            return result;
        }).when(pricing).findEffectivePrices(eq(storeId), anySet(), any(Instant.class));
        doAnswer(invocation -> {
            List<PromotionLine> lines = invocation.getArgument(1);
            Map<UUID, OfferEvaluation> result = new HashMap<>();
            for (PromotionLine line : lines) {
                BigDecimal base = line.unitPrice().multiply(BigDecimal.valueOf(line.quantity()));
                result.put(line.skuId(), OfferEvaluation.builder()
                        .skuId(line.skuId())
                        .base(base)
                        .discount(new BigDecimal("0.00"))
                        .net(base)
                        .currency("INR")
                        .reason(OfferOutcome.NO_ELIGIBLE_PROMOTION)
                        .build());
            }
            return result;
        }).when(promotions).evaluate(eq(storeId), anyList(), any(Instant.class));
    }

    @AfterEach
    void cleanup() {
        db.update("DELETE FROM cart.cart_item WHERE cart_id IN "
                        + "(SELECT id FROM cart.cart WHERE customer_id=:customer)",
                new MapSqlParameterSource("customer", customerId));
        db.update("DELETE FROM cart.cart WHERE customer_id=:customer",
                new MapSqlParameterSource("customer", customerId));
    }

    @Test
    void cartLifecycleQuotesAndCompletes() {
        CartResponse empty = cartService.getCart(accountId);
        assertThat(empty.revision()).isZero();
        assertThat(empty.valid()).isFalse();
        assertThat(empty.invalidReasons()).containsExactly(
                CartInvalidReason.ADDRESS_REQUIRED, CartInvalidReason.EMPTY_CART);

        CartResponse addressed = cartService.setAddress(accountId, 0,
                new SetCartAddressRequest(addressId, false));
        assertThat(addressed.revision()).isZero();
        assertThat(addressed.storeId()).isEqualTo(storeId);
        assertThat(addressed.valid()).isFalse();
        assertThat(addressed.invalidReasons()).containsExactly(CartInvalidReason.EMPTY_CART);

        CartResponse added = cartService.addItem(accountId, 0, new AddCartItemRequest(sku1, 2));
        assertThat(added.revision()).isEqualTo(1L);
        assertThat(added.lines()).hasSize(1);
        assertThat(added.lines().get(0).quantity()).isEqualTo(2);
        assertThat(added.subtotal()).isEqualByComparingTo("100.00");
        assertThat(added.total()).isEqualByComparingTo("100.00");
        assertThat(added.valid()).isTrue();
        assertThat(added.fingerprint()).hasSize(64);

        CartResponse incremented = cartService.addItem(accountId, 1, new AddCartItemRequest(sku1, 1));
        assertThat(incremented.revision()).isEqualTo(2L);
        assertThat(incremented.lines().get(0).quantity()).isEqualTo(3);
        assertThat(incremented.subtotal()).isEqualByComparingTo("150.00");

        CartResponse set = cartService.setItemQuantity(accountId, 2, sku1, new SetCartItemRequest(1));
        assertThat(set.revision()).isEqualTo(3L);
        assertThat(set.lines().get(0).quantity()).isEqualTo(1);
        assertThat(set.subtotal()).isEqualByComparingTo("50.00");

        CartCheckout checkout = cartApi.evaluateCheckout(customerId);
        assertThat(checkout.valid()).isTrue();
        assertThat(checkout.revision()).isEqualTo(3L);
        assertThat(checkout.fingerprint()).isEqualTo(set.fingerprint());
        assertThat(checkout.address().recipientName()).isEqualTo("Ravi");
        assertThat(checkout.lines()).hasSize(1);

        CartCheckout completed = cartApi.completeCheckout(customerId, 3L, checkout.fingerprint());
        assertThat(completed.revision()).isEqualTo(3L);
        assertError(() -> cartApi.evaluateCheckout(customerId), CartErrorCode.CART_NOT_FOUND,
                HttpStatus.NOT_FOUND);

        CartResponse afterComplete = cartService.getCart(accountId);
        assertThat(afterComplete.revision()).isZero();
        assertThat(afterComplete.lines()).isEmpty();
    }

    @Test
    void removeAndClearItemsAdvanceRevision() {
        cartService.setAddress(accountId, 0, new SetCartAddressRequest(addressId, false));
        cartService.addItem(accountId, 0, new AddCartItemRequest(sku1, 1));
        cartService.addItem(accountId, 1, new AddCartItemRequest(sku2, 1));

        CartResponse removed = cartService.removeItem(accountId, 2, sku1);
        assertThat(removed.revision()).isEqualTo(3L);
        assertThat(removed.lines()).hasSize(1);
        assertThat(removed.lines().get(0).skuId()).isEqualTo(sku2);

        CartResponse cleared = cartService.clearItems(accountId, 3);
        assertThat(cleared.revision()).isEqualTo(4L);
        assertThat(cleared.lines()).isEmpty();
        assertThat(cleared.invalidReasons()).containsExactly(CartInvalidReason.EMPTY_CART);
    }

    @Test
    void staleRevisionAndStoreChangeRequireReplace() {
        cartService.setAddress(accountId, 0, new SetCartAddressRequest(addressId, false));
        cartService.addItem(accountId, 0, new AddCartItemRequest(sku1, 1));

        assertConflict(() -> cartService.setAddress(accountId, 0,
                new SetCartAddressRequest(addressId, false)), CartErrorCode.CART_VERSION_CONFLICT);

        doReturn(decision(ServiceabilityOutcome.SERVICEABLE, otherStoreId, 2L))
                .when(serviceability).resolve(customerId, addressId);
        assertConflict(() -> cartService.setAddress(accountId, 1,
                new SetCartAddressRequest(addressId, false)), CartErrorCode.CART_STORE_CHANGED);

        CartResponse replaced = cartService.setAddress(accountId, 1,
                new SetCartAddressRequest(addressId, true));
        assertThat(replaced.storeId()).isEqualTo(otherStoreId);
        assertThat(replaced.revision()).isEqualTo(2L);
        assertThat(replaced.lines()).isEmpty();
        assertThat(replaced.valid()).isFalse();
        assertThat(replaced.invalidReasons()).containsExactly(CartInvalidReason.EMPTY_CART);
    }

    @Test
    void unserviceableAddressAndMissingCartAreRejected() {
        assertConflict(() -> cartService.addItem(accountId, 0, new AddCartItemRequest(sku1, 1)),
                CartErrorCode.CART_ADDRESS_REQUIRED);

        doReturn(decision(ServiceabilityOutcome.UNCOVERED, null, 1L))
                .when(serviceability).resolve(customerId, addressId);
        assertThatThrownBy(() -> cartService.setAddress(accountId, 0,
                new SetCartAddressRequest(addressId, false)))
                .isInstanceOfSatisfying(CartException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getCode()).isEqualTo(CartErrorCode.CART_ADDRESS_UNSERVICEABLE);
                });

        doReturn(decision(ServiceabilityOutcome.INVALID_ADDRESS, null, 1L))
                .when(serviceability).resolve(customerId, addressId);
        assertThatThrownBy(() -> cartService.setAddress(accountId, 0,
                new SetCartAddressRequest(addressId, false)))
                .isInstanceOfSatisfying(CartException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getCode()).isEqualTo(CartErrorCode.CART_ADDRESS_NOT_FOUND);
                });
    }

    @Test
    void purchasedLastPackCompletesWithoutRequotingAndRepeatLeavesNewCartAlone() {
        cartService.setAddress(accountId, 0, new SetCartAddressRequest(addressId, false));
        cartService.addItem(accountId, 0, new AddCartItemRequest(sku1, 1));
        var purchase = cartApi.evaluateCheckout(customerId);
        doReturn(Map.of(sku1, new StockAvailability(sku1, 0L)))
                .when(availability).store(eq(storeId), anySet());
        assertThat(cartApi.evaluateCheckout(customerId).valid()).isFalse();
        cartApi.completePurchasedCart(customerId, purchase.cartId(), purchase.revision());
        assertError(() -> cartApi.evaluateCheckout(customerId), CartErrorCode.CART_NOT_FOUND,
                HttpStatus.NOT_FOUND);
        doReturn(Map.of(sku2, new StockAvailability(sku2, 2L)))
                .when(availability).store(eq(storeId), anySet());
        cartService.setAddress(accountId, 0, new SetCartAddressRequest(addressId, false));
        cartService.addItem(accountId, 0, new AddCartItemRequest(sku2, 1));
        cartApi.completePurchasedCart(customerId, purchase.cartId(), purchase.revision());
        assertThat(cartApi.evaluateCheckout(customerId).cartId()).isNotEqualTo(purchase.cartId());
    }

    @Test
    void purchasedRevisionCannotCompleteLaterEdits() {
        cartService.setAddress(accountId, 0, new SetCartAddressRequest(addressId, false));
        cartService.addItem(accountId, 0, new AddCartItemRequest(sku1, 1));
        var purchase = cartApi.evaluateCheckout(customerId);
        cartService.addItem(accountId, 1, new AddCartItemRequest(sku1, 1));
        cartApi.completePurchasedCart(customerId, purchase.cartId(), purchase.revision());
        assertThat(cartApi.evaluateCheckout(customerId).revision()).isEqualTo(2L);
    }

    @Test
    void concurrentFirstAddressCreatesSingleActiveCart() throws Exception {
        var barrier = new CyclicBarrier(2);
        var resolutions = new AtomicInteger();
        // Both requests must observe no active cart before either inserts. Quoting resolves again.
        doAnswer(invocation -> {
            if (resolutions.incrementAndGet() <= 2) {
                barrier.await(10, TimeUnit.SECONDS);
            }
            return decision(ServiceabilityOutcome.SERVICEABLE, storeId, 1L);
        }).when(serviceability).resolve(customerId, addressId);

        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(this::attemptAddress);
            var second = pool.submit(this::attemptAddress);
            assertThat(first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertThat(db.queryForObject("SELECT count(*) FROM cart.cart "
                        + "WHERE customer_id=:customer AND status='ACTIVE'",
                new MapSqlParameterSource("customer", customerId), Long.class)).isEqualTo(1L);
    }

    private int attemptAddress() {
        try {
            cartService.setAddress(accountId, 0, new SetCartAddressRequest(addressId, false));
            return 1;
        } catch (CartException conflict) {
            assertThat(conflict.getCode()).isEqualTo(CartErrorCode.CART_VERSION_CONFLICT);
            return 0;
        }
    }

    @Test
    void expiredCartIsReplacedLazily() {
        cartService.setAddress(accountId, 0, new SetCartAddressRequest(addressId, false));
        cartService.addItem(accountId, 0, new AddCartItemRequest(sku1, 1));
        db.update("UPDATE cart.cart SET expires_at=:past "
                        + "WHERE customer_id=:customer AND status='ACTIVE'",
                new MapSqlParameterSource("past", Timestamp.from(Instant.now().minusSeconds(60)))
                        .addValue("customer", customerId));

        CartResponse expired = cartService.getCart(accountId);
        assertThat(expired.revision()).isZero();
        assertThat(expired.lines()).isEmpty();
        assertThat(db.queryForObject("SELECT status FROM cart.cart "
                        + "WHERE customer_id=:customer ORDER BY created_at DESC LIMIT 1",
                new MapSqlParameterSource("customer", customerId), String.class)).isEqualTo("EXPIRED");

        CartResponse recreated = cartService.setAddress(accountId, 0,
                new SetCartAddressRequest(addressId, false));
        assertThat(recreated.revision()).isZero();
        assertThat(recreated.storeId()).isEqualTo(storeId);
    }

    @Test
    void checkoutCompletionRejectsFingerprintAndRevisionDrift() {
        cartService.setAddress(accountId, 0, new SetCartAddressRequest(addressId, false));
        cartService.addItem(accountId, 0, new AddCartItemRequest(sku1, 1));
        CartCheckout first = cartApi.evaluateCheckout(customerId);
        assertThat(first.valid()).isTrue();

        priceQuotes.put(sku1, price(sku1, priceId1, "55.00", 2L));
        CartCheckout repriced = cartApi.evaluateCheckout(customerId);
        assertThat(repriced.fingerprint()).isNotEqualTo(first.fingerprint());

        assertConflict(() -> cartApi.completeCheckout(customerId, 1L, first.fingerprint()),
                CartErrorCode.CART_FINGERPRINT_CONFLICT);
        assertConflict(() -> cartApi.completeCheckout(customerId, 0L, repriced.fingerprint()),
                CartErrorCode.CART_VERSION_CONFLICT);

        CartCheckout completed = cartApi.completeCheckout(customerId, 1L, repriced.fingerprint());
        assertThat(completed.revision()).isEqualTo(1L);
    }

    private static void assertConflict(ThrowingCallable call, CartErrorCode code) {
        assertError(call, code, HttpStatus.CONFLICT);
    }

    private static void assertError(ThrowingCallable call, CartErrorCode code, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CartException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(code);
            assertThat(ex.getStatus()).isEqualTo(status);
        });
    }

    private static ServiceabilityDecision decision(ServiceabilityOutcome outcome, UUID storeId, long revision) {
        return ServiceabilityDecision.builder()
                .outcome(outcome)
                .addressId(UUID.randomUUID())
                .countryCode("IN")
                .postalCode("380015")
                .storeId(storeId)
                .coverageRevision(revision)
                .decisionTime(Instant.now())
                .build();
    }

    private CustomerAddressSnapshot address() {
        return new CustomerAddressSnapshot(
                addressId, customerId, null, null, "Ravi", "9999999999",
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
                .effectiveFrom(Instant.now().minusSeconds(60))
                .revision(revision)
                .build();
    }
}
