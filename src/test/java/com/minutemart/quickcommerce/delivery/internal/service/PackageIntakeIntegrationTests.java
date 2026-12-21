package com.minutemart.quickcommerce.delivery.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi.ReadyPackage;
import com.minutemart.quickcommerce.fulfillment.events.PackageReady;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("dev")
class PackageIntakeIntegrationTests {
    @MockitoBean(enforceOverride = true) private ReadyPackageApi packages;
    @Autowired private PackageIntake intake;
    @Autowired private PackageBackfill backfill;
    @Autowired private NamedParameterJdbcTemplate db;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private TransactionTemplate transactions;

    private final ReadyPackage item = sample();
    private final ReadyPackage other = sample();

    @AfterEach
    void cleanUp() {
        db.update("DELETE FROM delivery.package_intake WHERE package_id IN (:ids)",
                Map.of("ids", List.of(item.packageId(), other.packageId())));
    }

    @Test
    void committedEventUsesCurrentFulfillmentDetails() throws Exception {
        available(item);
        var event = new PackageReady(item.packageId(), other.orderId(), other.storeId(), 99);
        transactions.executeWithoutResult(status -> events.publishEvent(event));

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (count(item) == 0 && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(db.queryForObject("""
                SELECT count(*) FROM delivery.package_intake
                WHERE package_id = :id AND order_id = :orderId AND store_id = :storeId
                  AND total_packs = :packs AND received_at IS NOT NULL
                """, Map.of("id", item.packageId(), "orderId", item.orderId(),
                "storeId", item.storeId(), "packs", item.totalPacks()), Long.class)).isEqualTo(1L);
    }

    @Test
    void repeatedBackfillAdvancesPastStalePackagesAndRechecksCustody() {
        doReturn(List.of(item)).when(packages).readyAfter(null);
        doReturn(List.of(other)).when(packages).readyAfter(item.packageId());
        doReturn(List.of()).when(packages).readyAfter(other.packageId());
        doReturn(Optional.empty()).when(packages).ready(item.packageId());
        available(other);

        backfill.run();
        backfill.run();

        assertThat(count(item)).isZero();
        assertThat(count(other)).isEqualTo(1L);
    }

    @Test
    void concurrentBackfillAndLiveIntakeCreateOneReceipt() throws Exception {
        available(item);
        doReturn(List.of(item)).when(packages).readyAfter(null);
        doReturn(List.of()).when(packages).readyAfter(item.packageId());
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var sweep = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                backfill.run();
                return true;
            });
            var live = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                intake.receive(item.packageId());
                return true;
            });
            sweep.get(10, TimeUnit.SECONDS);
            live.get(10, TimeUnit.SECONDS);
        }
        assertThat(count(item)).isEqualTo(1L);
    }

    private void available(ReadyPackage row) {
        doReturn(Optional.of(row)).when(packages).ready(row.packageId());
    }

    private long count(ReadyPackage row) {
        return db.queryForObject("SELECT count(*) FROM delivery.package_intake WHERE package_id = :id",
                Map.of("id", row.packageId()), Long.class);
    }

    private static ReadyPackage sample() {
        return new ReadyPackage(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 3);
    }
}
