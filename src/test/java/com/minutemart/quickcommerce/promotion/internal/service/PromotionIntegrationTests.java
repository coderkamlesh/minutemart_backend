package com.minutemart.quickcommerce.promotion.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.api.OfferOutcome;
import com.minutemart.quickcommerce.promotion.api.PromotionApi;
import com.minutemart.quickcommerce.promotion.api.PromotionLine;
import com.minutemart.quickcommerce.promotion.internal.dto.EndPromotionRequest;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionHistoryResponse;
import com.minutemart.quickcommerce.promotion.internal.dto.SchedulePromotionRequest;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionErrorCode;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionHistoryAction;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import com.minutemart.quickcommerce.promotion.internal.exception.PromotionException;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
class PromotionIntegrationTests {
    @Autowired private PromotionService promotions;
    @Autowired private PromotionApi offers;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoSpyBean private CatalogSkuApi catalog;
    @MockitoSpyBean private StoreOperationsApi stores;

    private final UUID store = UUID.randomUUID();
    private final UUID otherStore = UUID.randomUUID();
    private final UUID sku = UUID.randomUUID();
    private final UUID otherSku = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();

    @BeforeEach
    void references() {
        doReturn(Optional.of(SkuSnapshot.builder().id(sku).status(SkuStatus.ACTIVE).build()))
                .when(catalog).findSku(sku);
        doReturn(Optional.of(SkuSnapshot.builder().id(otherSku).status(SkuStatus.ACTIVE).build()))
                .when(catalog).findSku(otherSku);
        doReturn(true).when(stores).exists(store);
        doReturn(true).when(stores).exists(otherStore);
    }

    @AfterEach
    void cleanup() {
        db.update("DELETE FROM promotion.promotion_history WHERE promotion_id IN "
                        + "(SELECT id FROM promotion.promotion WHERE store_id IN (:store, :otherStore))",
                new MapSqlParameterSource("store", store)
                        .addValue("otherStore", otherStore));
        db.update("DELETE FROM promotion.promotion WHERE store_id IN (:store, :otherStore)",
                new MapSqlParameterSource("store", store)
                        .addValue("otherStore", otherStore));
    }

    @Test
    void effectiveWindowSwitchesAtBoundaryAndIsStoreAndSkuScoped() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        Instant boundary = Instant.parse("2030-02-01T00:00:00Z");
        Instant end = Instant.parse("2030-03-01T00:00:00Z");
        var percent = promotions.schedule(percent(sku, "10.00", null, start, boundary), actor);
        var flat = promotions.schedule(flat(sku, "4.00", boundary, end), actor);

        assertThat(offers.evaluate(store, List.of(line("50.00", 2)), start.minusSeconds(1)).get(sku).reason())
                .isEqualTo(OfferOutcome.NO_ELIGIBLE_PROMOTION);
        var first = offers.evaluate(store, List.of(line("50.00", 2)), start).get(sku);
        assertThat(first.promotionId()).isEqualTo(percent.id());
        assertThat(first.promotionVersion()).isEqualTo(percent.version());
        assertThat(first.discount()).isEqualByComparingTo("10.00");
        assertThat(first.net()).isEqualByComparingTo("90.00");
        assertThat(offers.evaluate(store, List.of(line("50.00", 2)), boundary.minusMillis(1)).get(sku).promotionId())
                .isEqualTo(percent.id());

        var second = offers.evaluate(store, List.of(line("50.00", 2)), boundary).get(sku);
        assertThat(second.promotionId()).isEqualTo(flat.id());
        assertThat(second.discount()).isEqualByComparingTo("8.00");
        assertThat(second.net()).isEqualByComparingTo("92.00");
        assertThat(offers.evaluate(store, List.of(line("50.00", 2)), end).get(sku).reason())
                .isEqualTo(OfferOutcome.NO_ELIGIBLE_PROMOTION);
        assertThat(offers.evaluate(otherStore, List.of(line("50.00", 2)), start).get(sku).reason())
                .isEqualTo(OfferOutcome.NO_ELIGIBLE_PROMOTION);
        assertThat(offers.evaluate(store, List.of(new PromotionLine(otherSku, new BigDecimal("50.00"), "INR", 2)),
                start).get(otherSku).reason()).isEqualTo(OfferOutcome.NO_ELIGIBLE_PROMOTION);
    }

    @Test
    void storedTieIsDeterministic() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        var first = promotions.schedule(flat(sku, "4.00", start, null), actor);
        var second = promotions.schedule(flat(sku, "4.00", start, null), actor);
        var expected = first.id().compareTo(second.id()) < 0 ? first.id() : second.id();

        var result = offers.evaluate(store, List.of(line("50.00", 1)), start).get(sku);

        assertThat(result.promotionId()).isEqualTo(expected);
        assertThat(result.discount()).isEqualByComparingTo("4.00");
        assertThat(result.net()).isEqualByComparingTo("46.00");
    }

    @Test
    void lifecycleRecordsHistoryInOrderAndRejectsStaleOrTerminalWrites() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        Instant end = Instant.parse("2030-01-15T00:00:00Z");
        var scheduled = promotions.schedule(percent(sku, "10.00", "20.00", start, null), actor);
        var ended = promotions.end(scheduled.id(), scheduled.version(), new EndPromotionRequest(end), actor);

        assertThat(ended.effectiveUntil()).isEqualTo(end);
        assertThat(ended.version()).isEqualTo(scheduled.version() + 1);
        assertThat(offers.evaluate(store, List.of(line("50.00", 1)), end).get(sku).reason())
                .isEqualTo(OfferOutcome.NO_ELIGIBLE_PROMOTION);
        assertThat(offers.evaluate(store, List.of(line("50.00", 1)), end.minusSeconds(1)).get(sku).promotionId())
                .isEqualTo(scheduled.id());
        assertConflict(() -> promotions.end(scheduled.id(), ended.version(),
                        new EndPromotionRequest(Instant.parse("2030-01-10T00:00:00Z")), actor),
                PromotionErrorCode.PROMOTION_END_CONFLICT, HttpStatus.CONFLICT);
        assertConflict(() -> promotions.disable(scheduled.id(), scheduled.version(), actor),
                PromotionErrorCode.PROMOTION_VERSION_CONFLICT, HttpStatus.CONFLICT);

        var disabled = promotions.disable(scheduled.id(), ended.version(), actor);
        assertThat(disabled.status()).isEqualTo(PromotionStatus.DISABLED);
        assertThat(disabled.version()).isEqualTo(ended.version() + 1);
        assertThat(offers.evaluate(store, List.of(line("50.00", 1)), start).get(sku).reason())
                .isEqualTo(OfferOutcome.NO_ELIGIBLE_PROMOTION);
        assertConflict(() -> promotions.disable(scheduled.id(), disabled.version(), actor),
                PromotionErrorCode.PROMOTION_STATE_CONFLICT, HttpStatus.CONFLICT);

        var second = promotions.schedule(flat(sku, "4.00", start, null), actor);
        var secondDisabled = promotions.disable(second.id(), second.version(), actor);
        assertConflict(() -> promotions.end(second.id(), secondDisabled.version(), new EndPromotionRequest(end), actor),
                PromotionErrorCode.PROMOTION_STATE_CONFLICT, HttpStatus.CONFLICT);

        var history = promotions.history(scheduled.id());
        assertThat(history.stream().map(PromotionHistoryResponse::action).toList())
                .containsExactly(PromotionHistoryAction.DISABLED, PromotionHistoryAction.ENDED,
                        PromotionHistoryAction.SCHEDULED);
        assertThat(history.get(0).actorId()).isEqualTo(actor);
    }

    @Test
    void unknownStoreOrSkuAndInvalidRulesAreRejectedBeforePersisting() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        assertConflict(() -> promotions.schedule(percent(sku, "101.00", null, start, null), actor),
                PromotionErrorCode.PROMOTION_INVALID, HttpStatus.BAD_REQUEST);
        UUID missingStore = UUID.randomUUID();
        assertConflict(() -> promotions.schedule(new SchedulePromotionRequest(missingStore, sku, "Offer",
                        DiscountType.FLAT, new BigDecimal("1.00"), null, start, null), actor),
                PromotionErrorCode.PROMOTION_STORE_NOT_FOUND, HttpStatus.NOT_FOUND);
        UUID missingSku = UUID.randomUUID();
        doReturn(Optional.empty()).when(catalog).findSku(missingSku);
        assertConflict(() -> promotions.schedule(flat(missingSku, "1.00", start, null), actor),
                PromotionErrorCode.PROMOTION_SKU_NOT_FOUND, HttpStatus.NOT_FOUND);
        assertThat(db.queryForObject("SELECT count(*) FROM promotion.promotion WHERE store_id IN (:store, :missingStore)",
                new MapSqlParameterSource("store", store)
                        .addValue("missingStore", missingStore), Long.class)).isZero();
    }

    @Test
    void evaluationValidatesLinesAndRejectsCurrencyMismatch() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        assertThat(offers.evaluate(null, List.of(line("50.00", 1)), start)).isEmpty();
        assertThat(offers.evaluate(store, List.of(), start)).isEmpty();
        assertThat(offers.evaluate(store, List.of(line("50.00", 1)), null)).isEmpty();

        assertConflict(() -> offers.evaluate(store,
                        List.of(new PromotionLine(sku, new BigDecimal("50.00"), "USD", 1)), start),
                PromotionErrorCode.PROMOTION_CURRENCY_MISMATCH, HttpStatus.BAD_REQUEST);
        assertConflict(() -> offers.evaluate(store, List.of(line("50.00", 1), line("50.00", 2)), start),
                PromotionErrorCode.PROMOTION_EVALUATION_INVALID, HttpStatus.BAD_REQUEST);
        assertConflict(() -> offers.evaluate(store, List.of(line("50.00", 0)), start),
                PromotionErrorCode.PROMOTION_EVALUATION_INVALID, HttpStatus.BAD_REQUEST);
        assertConflict(() -> offers.evaluate(store,
                        List.of(new PromotionLine(sku, new BigDecimal("0.00"), "INR", 1)), start),
                PromotionErrorCode.PROMOTION_EVALUATION_INVALID, HttpStatus.BAD_REQUEST);
        assertConflict(() -> offers.evaluate(store,
                        List.of(new PromotionLine(sku, new BigDecimal("1.001"), "INR", 1)), start),
                PromotionErrorCode.PROMOTION_EVALUATION_INVALID, HttpStatus.BAD_REQUEST);
    }

    @Test
    void concurrentDisableWithSameVersionOnlyOneWins() throws Exception {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        var scheduled = promotions.schedule(flat(sku, "4.00", start, null), actor);
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attemptDisable(barrier, scheduled.id(), scheduled.version()));
            var second = pool.submit(() -> attemptDisable(barrier, scheduled.id(), scheduled.version()));
            assertThat(first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertThat(db.queryForObject("SELECT count(*) FROM promotion.promotion_history "
                        + "WHERE promotion_id=:promotion AND action='DISABLED'",
                new MapSqlParameterSource("promotion", scheduled.id()), Long.class)).isEqualTo(1L);
    }

    @Test
    void listGetAndHistoryQueriesValidateScopeAndPaging() {
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        var first = promotions.schedule(flat(sku, "4.00", start, null), actor);
        promotions.schedule(flat(otherSku, "5.00", start, null), actor);

        var page = promotions.list(store, sku, PromotionStatus.ENABLED, 0, 20);
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.items().get(0).id()).isEqualTo(first.id());
        assertThat(promotions.get(first.id()).name()).isEqualTo("Flat offer");
        assertThat(promotions.list(store, sku, PromotionStatus.DISABLED, 0, 20).totalElements()).isZero();
        assertThat(promotions.history(first.id())).hasSize(1);

        assertConflict(() -> promotions.get(UUID.randomUUID()), PromotionErrorCode.PROMOTION_NOT_FOUND,
                HttpStatus.NOT_FOUND);
        assertConflict(() -> promotions.history(UUID.randomUUID()), PromotionErrorCode.PROMOTION_NOT_FOUND,
                HttpStatus.NOT_FOUND);
        assertConflict(() -> promotions.list(null, null, null, 0, 101), PromotionErrorCode.PROMOTION_PAGE_INVALID,
                HttpStatus.BAD_REQUEST);
    }

    private int attemptDisable(CyclicBarrier start, UUID id, long version) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            promotions.disable(id, version, actor);
            return 1;
        } catch (PromotionException conflict) {
            assertThat(conflict.getCode()).isEqualTo(PromotionErrorCode.PROMOTION_VERSION_CONFLICT);
            return 0;
        }
    }

    private SchedulePromotionRequest percent(UUID targetSku, String value, String cap, Instant from, Instant until) {
        return new SchedulePromotionRequest(store, targetSku, "Percentage offer", DiscountType.PERCENTAGE,
                new BigDecimal(value), cap == null ? null : new BigDecimal(cap), from, until);
    }

    private SchedulePromotionRequest flat(UUID targetSku, String value, Instant from, Instant until) {
        return new SchedulePromotionRequest(store, targetSku, "Flat offer", DiscountType.FLAT,
                new BigDecimal(value), null, from, until);
    }

    private PromotionLine line(String unitPrice, int quantity) {
        return new PromotionLine(sku, new BigDecimal(unitPrice), "INR", quantity);
    }

    private static void assertConflict(ThrowingCallable call, PromotionErrorCode code, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(PromotionException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(code);
            assertThat(ex.getStatus()).isEqualTo(status);
        });
    }
}
