package com.minutemart.quickcommerce.inventory.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Removal;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Result;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi;
import com.minutemart.quickcommerce.inventory.api.PickAllocationApi;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.BalanceChecks;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@ActiveProfiles("dev")
class OrderReservationIntegrationTests {
    @Autowired private StockReservationApi reservations;
    @Autowired private PickAllocationApi picking;
    @Autowired private OrderConsumptionApi consumption;
    @Autowired private BalanceChecks balances;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoBean private StoreTransferApi stores;
    @MockitoBean private StoreStockApi bins;
    @MockitoSpyBean private StoreOperationsApi operations;

    private final UUID store = UUID.randomUUID();
    private final UUID bin = UUID.randomUUID();
    private final UUID sku = UUID.randomUUID();
    private final UUID location = UUID.randomUUID();
    private final UUID batch = UUID.randomUUID();

    // Independent transactions need committed fixtures. Cleanup is scoped to this test's random IDs.
    @BeforeEach
    void seed() {
        when(stores.eligibleStorage(eq(store), any())).thenReturn(Map.of(sku, "DRY"));
        doReturn(true).when(operations).canAcceptOrders(store);
        when(bins.bins(store, "DRY")).thenReturn(List.of(new StoreStockApi.Bin(bin, "DRY", BigDecimal.ZERO)));
        db.update("INSERT INTO inventory.stock_location(id,location_type,reference_id,status) VALUES (:location,'STORE',:store,'ACTIVE')",
                new MapSqlParameterSource("location", location)
                        .addValue("store", store));
        db.update("""
                INSERT INTO inventory.inventory_batch(id,sku_id,seller_id,batch_number,unit_cost,currency,pack_volume_m3,status)
                VALUES (:batch,:sku,:source,'hold',1,'INR',0.01,'ACTIVE')
                """,
                new MapSqlParameterSource("batch", batch)
                        .addValue("sku", sku)
                        .addValue("source", UUID.randomUUID()));
        db.update("""
                INSERT INTO inventory.stock(id,stock_location_id,sku_id,batch_id,bin_id,on_hand_quantity,
                    reserved_quantity,blocked_quantity,version) VALUES (:id,:location,:sku,:batch,:bin,1,0,0,0)
                """,
                new MapSqlParameterSource("id", UUID.randomUUID())
                        .addValue("location", location)
                        .addValue("sku", sku)
                        .addValue("batch", batch)
                        .addValue("bin", bin));
    }

    @AfterEach
    void cleanup() {
        db.update("""
                DELETE FROM inventory.stock_movement WHERE stock_id IN
                (SELECT id FROM inventory.stock WHERE stock_location_id=:location)
                """, Map.of("location", location));
        String holds = "SELECT id FROM inventory.stock_reservation WHERE store_id=:store";
        db.update("DELETE FROM inventory.stock_reservation_history WHERE reservation_id IN (" + holds + ")",
                new MapSqlParameterSource("store", store));
        db.update("DELETE FROM inventory.stock_reservation_allocation WHERE reservation_item_id IN "
                + "(SELECT id FROM inventory.stock_reservation_item WHERE reservation_id IN (" + holds + "))",
                new MapSqlParameterSource("store", store));
        db.update("DELETE FROM inventory.stock_reservation_item WHERE reservation_id IN (" + holds + ")",
                new MapSqlParameterSource("store", store));
        db.update("DELETE FROM inventory.stock_reservation WHERE store_id=:store",
                new MapSqlParameterSource("store", store));
        db.update("DELETE FROM inventory.stock WHERE stock_location_id=:location",
                new MapSqlParameterSource("location", location));
        db.update("DELETE FROM inventory.inventory_batch WHERE id=:batch",
                new MapSqlParameterSource("batch", batch));
        db.update("DELETE FROM inventory.stock_location WHERE id=:location",
                new MapSqlParameterSource("location", location));
    }

    private StockReservationApi.ReserveStockCommand command() {
        var order = UUID.randomUUID();
        return new StockReservationApi.ReserveStockCommand(order, store, order.toString(),
                List.of(new StockReservationApi.Line(sku, 1)));
    }

    private int attempt(CyclicBarrier start) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            reservations.reserve(command());
            return 1;
        } catch (TransferException unavailable) {
            return 0;
        }
    }

    @Test
    void pickingRequiresConfirmedMatchingHoldAndRechecksLotAndBinWithoutPosting() {
        var command = command();
        var hold = reservations.reserve(command);
        var order = command.orderId();
        assertThat(picking.confirmed(store, order, hold.id())).isEmpty();
        reservations.confirm(new StockReservationApi.ConfirmReservationCommand(order, hold.id()));
        assertThat(picking.confirmed(UUID.randomUUID(), order, hold.id())).isEmpty();
        assertThat(picking.confirmed(store, UUID.randomUUID(), hold.id())).isEmpty();
        assertThat(picking.confirmed(store, order, UUID.randomUUID())).isEmpty();
        var lines = picking.confirmed(store, order, hold.id());
        assertThat(lines).hasSize(1);
        var line = lines.getFirst();
        assertThat(line.eligible()).isTrue();
        assertThat(line.batchId()).isEqualTo(batch);
        assertThat(line.binId()).isEqualTo(bin);
        assertThat(line.skuId()).isEqualTo(sku);
        assertThat(line.reservedPacks()).isEqualTo(1L);

        when(bins.bins(store, "DRY")).thenReturn(List.of());
        assertThat(picking.confirmed(store, order, hold.id()).getFirst().eligible()).isFalse();
        when(bins.bins(store, "DRY")).thenReturn(List.of(new StoreStockApi.Bin(bin, "DRY", BigDecimal.ZERO)));
        db.update("UPDATE inventory.inventory_batch SET expiry_date = :expiry WHERE id = :batch",
                Map.of("expiry", InventoryDates.today().minusDays(1), "batch", batch));
        assertThat(picking.confirmed(store, order, hold.id()).getFirst().eligible()).isFalse();
        assertThat(db.queryForObject("""
                SELECT count(*) FROM inventory.stock WHERE stock_location_id = :location
                    AND on_hand_quantity = 1 AND reserved_quantity = 1
                """, Map.of("location", location), Long.class)).isEqualTo(1L);
    }

    @Test
    void removalPostsOnceAndBlocksReleaseEvenAfterReplay() {
        db.update("UPDATE inventory.stock SET on_hand_quantity=5 WHERE stock_location_id=:location",
                Map.of("location", location));
        var removal = confirmedRemoval(2);
        doAnswer(call -> {
            BigDecimal delta = call.getArgument(3);
            assertThat(delta).isEqualByComparingTo("-0.02");
            return null;
        }).when(bins).adjust(eq(store), eq(bin), any(), any(), eq(removal.actorId()));
        assertThat(consumption.consume(removal)).isEqualTo(Result.CONSUMED);
        assertThat(consumption.consume(removal)).isEqualTo(Result.CONSUMED);
        verify(bins, times(1)).adjust(eq(store), eq(bin), any(), any(), eq(removal.actorId()));
        assertBalances(3, 0, 1);
        assertThat(reservations.getByOrderId(removal.orderId()).orElseThrow().status())
                .isEqualTo(StockReservationApi.Status.CONSUMED);
        assertThatThrownBy(() -> reservations.release(new StockReservationApi.ReleaseReservationCommand(
                removal.orderId(), removal.reservationId(), "late cancellation"))).isInstanceOf(TransferException.class);
        assertThat(consumption.consume(new Removal(store, removal.orderId(), removal.reservationId(),
                removal.taskId(), UUID.randomUUID(), removal.actorId(), removal.authorizedRole(),
                removal.deadline(), removal.packsByAllocation()))).isEqualTo(Result.REJECTED);
        assertBalances(3, 0, 1);
        assertThat(balances.differences(location, InventoryDates.today()).stream()
                .filter(row -> row.category().equals("ORDER_OUT") || row.category().equals("RESERVED")).toList())
                .isEmpty();
        db.update("""
                UPDATE inventory.stock_movement SET quantity=1
                WHERE reference_type='ORDER_ALLOCATION' AND reference_id=:allocation
                """, Map.of("allocation", removal.packsByAllocation().keySet().iterator().next()));
        assertThat(balances.differences(location, InventoryDates.today()).stream()
                .filter(row -> row.category().equals("ORDER_OUT")).toList()).hasSize(1);
    }

    @Test
    void concurrentConsumptionHasOneLedgerAndCapacityEffect() throws Exception {
        var removal = confirmedRemoval(1);
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return consumption.consume(removal);
            });
            var second = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return consumption.consume(removal);
            });
            assertThat(first.get(20, TimeUnit.SECONDS)).isEqualTo(Result.CONSUMED);
            assertThat(second.get(20, TimeUnit.SECONDS)).isEqualTo(Result.CONSUMED);
        }
        assertBalances(0, 0, 1);
        verify(bins, times(1)).adjust(eq(store), eq(bin), any(), any(), eq(removal.actorId()));
    }

    @Test
    void capacityFailureOnSecondBinRollsBackAllStockAndLedgerEntries() {
        var secondBin = UUID.randomUUID();
        when(bins.bins(store, "DRY")).thenReturn(List.of(new StoreStockApi.Bin(bin, "DRY", BigDecimal.ZERO),
                new StoreStockApi.Bin(secondBin, "DRY", BigDecimal.ZERO)));
        db.update("""
                INSERT INTO inventory.stock(id,stock_location_id,sku_id,batch_id,bin_id,on_hand_quantity,
                    reserved_quantity,blocked_quantity,version) VALUES (:id,:location,:sku,:batch,:bin,1,0,0,0)
                """, Map.of("id", UUID.randomUUID(), "location", location, "sku", sku, "batch", batch, "bin", secondBin));
        var removal = confirmedRemoval(2);
        var calls = new AtomicInteger();
        doAnswer(call -> {
            if (calls.incrementAndGet() == 2) {
                throw new IllegalStateException("Capacity failure");
            }
            return null;
        }).when(bins).adjust(eq(store), any(), any(), any(), eq(removal.actorId()));
        assertThatThrownBy(() -> consumption.consume(removal))
                .isInstanceOf(IllegalStateException.class).hasMessage("Capacity failure");
        assertBalances(2, 2, 0);
        assertThat(reservations.getByOrderId(removal.orderId()).orElseThrow().status())
                .isEqualTo(StockReservationApi.Status.CONFIRMED);
        assertThat(consumption.consume(removal)).isEqualTo(Result.CONSUMED);
        assertBalances(0, 0, 2);
    }

    @Test
    void expiredLotAndIncompleteScanCannotBeConsumed() {
        var removal = confirmedRemoval(1);
        var missing = new Removal(store, removal.orderId(), removal.reservationId(), removal.taskId(),
                removal.operationId(), removal.actorId(), removal.authorizedRole(), removal.deadline(), Map.of());
        assertThat(consumption.consume(missing)).isEqualTo(Result.REJECTED);
        db.update("UPDATE inventory.inventory_batch SET expiry_date=:yesterday WHERE id=:batch",
                Map.of("yesterday", InventoryDates.today().minusDays(1), "batch", batch));
        assertThat(consumption.consume(removal)).isEqualTo(Result.REJECTED);
        assertBalances(1, 1, 0);
    }

    private Removal confirmedRemoval(long packs) {
        var order = UUID.randomUUID();
        var hold = reservations.reserve(new StockReservationApi.ReserveStockCommand(order, store,
                order.toString(), List.of(new StockReservationApi.Line(sku, packs))));
        reservations.confirm(new StockReservationApi.ConfirmReservationCommand(order, hold.id()));
        var counts = picking.confirmed(store, order, hold.id()).stream().collect(Collectors.toMap(
                PickAllocationApi.Allocation::allocationId, PickAllocationApi.Allocation::reservedPacks));
        return new Removal(store, order, hold.id(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "STORE_STAFF", Instant.now().plusSeconds(600), counts);
    }

    private void assertBalances(long onHand, long reserved, long postings) {
        var args = Map.of("location", location);
        assertThat(db.queryForObject("SELECT sum(on_hand_quantity) FROM inventory.stock WHERE stock_location_id=:location",
                args, Long.class)).isEqualTo(onHand);
        assertThat(db.queryForObject("SELECT sum(reserved_quantity) FROM inventory.stock WHERE stock_location_id=:location",
                args, Long.class)).isEqualTo(reserved);
        assertThat(db.queryForObject("""
                SELECT count(*) FROM inventory.stock_movement m JOIN inventory.stock s ON s.id=m.stock_id
                WHERE s.stock_location_id=:location AND m.movement_type='ORDER_OUT'
                """, args, Long.class)).isEqualTo(postings);
    }

    @Test
    void onlyOneOrderCanTakeTheLastPack() throws Exception {
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attempt(start));
            var second = pool.submit(() -> attempt(start));
            assertThat(first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertThat(db.queryForObject("SELECT reserved_quantity FROM inventory.stock WHERE stock_location_id=:location",
                new MapSqlParameterSource("location", location), Long.class)).isEqualTo(1L);
        assertThat(db.queryForObject("SELECT count(*) FROM inventory.stock_reservation WHERE store_id=:store",
                new MapSqlParameterSource("store", store), Long.class)).isEqualTo(1L);
    }

    @Test
    void lateConfirmationReleasesExactlyOnceAndDoesNotReopenTheOrder() {
        var command = command();
        var hold = reservations.reserve(command);
        db.update("""
                UPDATE inventory.stock_reservation SET created_at=CURRENT_TIMESTAMP-interval '20 minutes',
                    expires_at=CURRENT_TIMESTAMP-interval '5 minutes' WHERE id=:id
                """,
                new MapSqlParameterSource("id", hold.id()));
        var confirm = new StockReservationApi.ConfirmReservationCommand(command.orderId(), hold.id());
        assertThat(reservations.confirm(confirm).status()).isEqualTo(StockReservationApi.Status.EXPIRED);
        assertThat(reservations.reserve(command).status()).isEqualTo(StockReservationApi.Status.EXPIRED);
        assertThat(reservations.reserve(command()).status()).isEqualTo(StockReservationApi.Status.ACTIVE);
    }
}
