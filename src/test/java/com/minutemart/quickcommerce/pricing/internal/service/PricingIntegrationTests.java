package com.minutemart.quickcommerce.pricing.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.pricing.api.PricingApi;
import com.minutemart.quickcommerce.pricing.internal.dto.EndPriceRequest;
import com.minutemart.quickcommerce.pricing.internal.dto.SchedulePriceRequest;
import com.minutemart.quickcommerce.pricing.internal.enums.PricingErrorCode;
import com.minutemart.quickcommerce.pricing.internal.exception.PricingException;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
class PricingIntegrationTests {
    @Autowired private PricingService pricing;
    @Autowired private PricingApi quotes;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoSpyBean private CatalogSkuApi catalog;
    @MockitoSpyBean private StoreOperationsApi stores;

    private final UUID store = UUID.randomUUID();
    private final UUID otherStore = UUID.randomUUID();
    private final UUID sku = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();

    @BeforeEach
    void references() {
        doReturn(Optional.of(SkuSnapshot.builder().id(sku).status(SkuStatus.ACTIVE).build()))
                .when(catalog).findSku(sku);
        doReturn(true).when(stores).exists(store);
    }

    @AfterEach
    void cleanup() {
        db.update("DELETE FROM pricing.sku_price_history WHERE price_id IN "
                        + "(SELECT id FROM pricing.sku_price WHERE store_id=:store)",
                new MapSqlParameterSource("store", store));
        db.update("DELETE FROM pricing.sku_price WHERE store_id=:store",
                new MapSqlParameterSource("store", store));
        db.update("DELETE FROM pricing.price_scope WHERE store_id=:store",
                new MapSqlParameterSource("store", store));
    }

    @Test
    void adjacentIntervalsSwitchAtBoundaryAndStayStoreScoped() {
        Instant firstStart = Instant.parse("2030-01-01T00:00:00Z");
        Instant boundary = Instant.parse("2030-02-01T00:00:00Z");
        Instant secondEnd = Instant.parse("2030-03-01T00:00:00Z");
        var first = pricing.schedule(new SchedulePriceRequest(store, sku, new BigDecimal("40.00"), firstStart,
                boundary), actor);
        var second = pricing.schedule(new SchedulePriceRequest(store, sku, new BigDecimal("42.50"), boundary,
                secondEnd), actor);

        assertThat(first.revision()).isEqualTo(1L);
        assertThat(second.revision()).isEqualTo(2L);
        assertThat(quotes.findEffectivePrices(store, Set.of(sku), firstStart.minusSeconds(1))).isEmpty();
        assertThat(quotes.findEffectivePrices(store, Set.of(sku), firstStart).get(sku).priceId())
                .isEqualTo(first.id());
        assertThat(quotes.findEffectivePrices(store, Set.of(sku), boundary.minusMillis(1)).get(sku).priceId())
                .isEqualTo(first.id());
        var atBoundary = quotes.findEffectivePrices(store, Set.of(sku), boundary).get(sku);
        assertThat(atBoundary.priceId()).isEqualTo(second.id());
        assertThat(atBoundary.amount()).isEqualByComparingTo("42.50");
        assertThat(atBoundary.currency()).isEqualTo("INR");
        assertThat(quotes.findEffectivePrices(store, Set.of(sku), secondEnd)).isEmpty();
        assertThat(quotes.findEffectivePrices(otherStore, Set.of(sku), firstStart)).isEmpty();
    }

    @Test
    void concurrentOverlappingSchedulesCannotBothWin() throws Exception {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        Instant end = Instant.parse("2030-02-01T00:00:00Z");
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attempt(barrier, start, end));
            var second = pool.submit(() -> attempt(barrier, start, end));
            assertThat(first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertThat(db.queryForObject("SELECT count(*) FROM pricing.sku_price WHERE store_id=:store AND sku_id=:sku",
                new MapSqlParameterSource("store", store)
                        .addValue("sku", sku), Long.class)).isEqualTo(1L);
        assertThat(db.queryForObject("SELECT count(*) FROM pricing.sku_price_history WHERE price_id IN "
                + "(SELECT id FROM pricing.sku_price WHERE store_id=:store)",
                new MapSqlParameterSource("store", store), Long.class)).isEqualTo(1L);
    }

    private int attempt(CyclicBarrier start, Instant from, Instant until) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            pricing.schedule(new SchedulePriceRequest(store, sku, new BigDecimal("42.50"), from, until), actor);
            return 1;
        } catch (PricingException conflict) {
            assertThat(conflict.getCode()).isEqualTo(PricingErrorCode.PRICE_OVERLAP);
            return 0;
        }
    }

    @Test
    void endingShortensIntervalRecordsHistoryAndRejectsStaleWrites() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        Instant end = Instant.parse("2030-01-15T00:00:00Z");
        var scheduled = pricing.schedule(new SchedulePriceRequest(store, sku, new BigDecimal("42.50"), start, null),
                actor);
        var ended = pricing.end(scheduled.id(), scheduled.version(), new EndPriceRequest(end), actor);

        assertThat(ended.effectiveUntil()).isEqualTo(end);
        assertThat(ended.version()).isEqualTo(scheduled.version() + 1);
        assertThat(quotes.findEffectivePrices(store, Set.of(sku), end)).isEmpty();
        assertThat(quotes.findEffectivePrices(store, Set.of(sku), end.minusSeconds(1))).containsKey(sku);

        assertThatThrownBy(() -> pricing.end(scheduled.id(), scheduled.version(),
                new EndPriceRequest(Instant.parse("2030-01-20T00:00:00Z")), actor))
                .isInstanceOfSatisfying(PricingException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getCode()).isEqualTo(PricingErrorCode.PRICE_VERSION_CONFLICT);
                });
        assertThatThrownBy(() -> pricing.end(scheduled.id(), ended.version(), new EndPriceRequest(end), actor))
                .isInstanceOfSatisfying(PricingException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(PricingErrorCode.PRICE_END_CONFLICT));
        assertThat(db.queryForObject("SELECT count(*) FROM pricing.sku_price_history WHERE price_id=:price",
                new MapSqlParameterSource("price", scheduled.id()), Long.class)).isEqualTo(2L);
    }

    @Test
    void successiveShorteningsPreserveBothDeadlinesAndTheOriginalSchedule() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        var price = pricing.schedule(new SchedulePriceRequest(store, sku, new BigDecimal("10.00"),
                start, start.plusSeconds(300)), actor);
        var first = pricing.end(price.id(), price.version(), new EndPriceRequest(start.plusSeconds(200)), actor);
        var second = pricing.end(price.id(), first.version(), new EndPriceRequest(start.plusSeconds(100)), actor);

        assertThat(second.version()).isEqualTo(price.version() + 2);
        assertThat(quotes.findEffectivePrices(store, Set.of(sku), start.plusSeconds(100))).isEmpty();
        assertThat(db.queryForList("""
                SELECT action FROM pricing.sku_price_history
                WHERE price_id = :price ORDER BY effective_until DESC
                """,
                new MapSqlParameterSource("price", price.id()), String.class))
                .containsExactly("SCHEDULED", "ENDED", "ENDED");
    }

    @Test
    void openEndedScheduleCannotCoverAnExistingFutureWindow() {
        var start = Instant.parse("2030-01-01T00:00:00Z");
        var later = start.plusSeconds(60);
        pricing.schedule(new SchedulePriceRequest(store, sku, BigDecimal.TEN, later, later.plusSeconds(60)), actor);

        assertThatThrownBy(() -> pricing.schedule(
                new SchedulePriceRequest(store, sku, BigDecimal.ONE, start, null), actor))
                .isInstanceOfSatisfying(PricingException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(PricingErrorCode.PRICE_OVERLAP));
        var adjacent = pricing.schedule(new SchedulePriceRequest(store, sku, BigDecimal.ONE, start, later), actor);
        assertThat(adjacent.revision()).isEqualTo(2L);
        assertThat(quotes.findEffectivePrices(store, Set.of(sku), later).get(sku).amount())
                .isEqualByComparingTo(BigDecimal.TEN);
    }

    @Test
    void missingRequestsAreRejectedBeforeLookingUpReferences() {
        assertThatThrownBy(() -> pricing.schedule(null, actor))
                .isInstanceOfSatisfying(PricingException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(PricingErrorCode.PRICE_INVALID));
        assertThatThrownBy(() -> pricing.end(UUID.randomUUID(), 0, null, actor))
                .isInstanceOfSatisfying(PricingException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(PricingErrorCode.PRICE_INVALID));
    }

    @Test
    void unknownStoreOrSkuIsRejectedBeforeCreatingAPrice() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        UUID missingStore = UUID.randomUUID();
        assertThatThrownBy(() -> pricing.schedule(new SchedulePriceRequest(missingStore, sku,
                new BigDecimal("1.00"), start, null), actor))
                .isInstanceOfSatisfying(PricingException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getCode()).isEqualTo(PricingErrorCode.PRICE_STORE_NOT_FOUND);
                });
        UUID missingSku = UUID.randomUUID();
        doReturn(Optional.empty()).when(catalog).findSku(missingSku);
        assertThatThrownBy(() -> pricing.schedule(new SchedulePriceRequest(store, missingSku,
                new BigDecimal("1.00"), start, null), actor))
                .isInstanceOfSatisfying(PricingException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(PricingErrorCode.PRICE_SKU_NOT_FOUND));
        assertThat(db.queryForObject("SELECT count(*) FROM pricing.sku_price WHERE store_id=:store",
                new MapSqlParameterSource("store", store), Long.class)).isZero();
    }
}
