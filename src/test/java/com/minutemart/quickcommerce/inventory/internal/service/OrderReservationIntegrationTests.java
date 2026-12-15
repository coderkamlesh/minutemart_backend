package com.minutemart.quickcommerce.inventory.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@ActiveProfiles("dev")
class OrderReservationIntegrationTests {
    @Autowired private StockReservationApi reservations;
    @Autowired private JdbcClient db;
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
        db.sql("INSERT INTO inventory.stock_location(id,location_type,reference_id,status) VALUES (?,'STORE',?,'ACTIVE')")
                .params(location, store).update();
        db.sql("""
                INSERT INTO inventory.inventory_batch(id,sku_id,seller_id,batch_number,unit_cost,currency,pack_volume_m3,status)
                VALUES (?,?,?,'hold',1,'INR',0.01,'ACTIVE')
                """).params(batch, sku, UUID.randomUUID()).update();
        db.sql("""
                INSERT INTO inventory.stock(id,stock_location_id,sku_id,batch_id,bin_id,on_hand_quantity,
                    reserved_quantity,blocked_quantity,version) VALUES (?,?,?,?,?,1,0,0,0)
                """).params(UUID.randomUUID(), location, sku, batch, bin).update();
    }

    @AfterEach
    void cleanup() {
        String holds = "SELECT id FROM inventory.stock_reservation WHERE store_id=?";
        db.sql("DELETE FROM inventory.stock_reservation_history WHERE reservation_id IN (" + holds + ")").param(store).update();
        db.sql("DELETE FROM inventory.stock_reservation_allocation WHERE reservation_item_id IN "
                + "(SELECT id FROM inventory.stock_reservation_item WHERE reservation_id IN (" + holds + "))").param(store).update();
        db.sql("DELETE FROM inventory.stock_reservation_item WHERE reservation_id IN (" + holds + ")").param(store).update();
        db.sql("DELETE FROM inventory.stock_reservation WHERE store_id=?").param(store).update();
        db.sql("DELETE FROM inventory.stock WHERE stock_location_id=?").param(location).update();
        db.sql("DELETE FROM inventory.inventory_batch WHERE id=?").param(batch).update();
        db.sql("DELETE FROM inventory.stock_location WHERE id=?").param(location).update();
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
    void onlyOneOrderCanTakeTheLastPack() throws Exception {
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attempt(start));
            var second = pool.submit(() -> attempt(start));
            assertThat(first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertThat(db.sql("SELECT reserved_quantity FROM inventory.stock WHERE stock_location_id=?")
                .param(location).query(Long.class).single()).isEqualTo(1L);
        assertThat(db.sql("SELECT count(*) FROM inventory.stock_reservation WHERE store_id=?")
                .param(store).query(Long.class).single()).isEqualTo(1L);
    }

    @Test
    void lateConfirmationReleasesExactlyOnceAndDoesNotReopenTheOrder() {
        var command = command();
        var hold = reservations.reserve(command);
        db.sql("""
                UPDATE inventory.stock_reservation SET created_at=CURRENT_TIMESTAMP-interval '20 minutes',
                    expires_at=CURRENT_TIMESTAMP-interval '5 minutes' WHERE id=?
                """).param(hold.id()).update();
        var confirm = new StockReservationApi.ConfirmReservationCommand(command.orderId(), hold.id());
        assertThat(reservations.confirm(confirm).status()).isEqualTo(StockReservationApi.Status.EXPIRED);
        assertThat(reservations.reserve(command).status()).isEqualTo(StockReservationApi.Status.EXPIRED);
        assertThat(reservations.reserve(command()).status()).isEqualTo(StockReservationApi.Status.ACTIVE);
    }
}
