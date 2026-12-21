package com.minutemart.quickcommerce.inventory.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.minutemart.quickcommerce.inventory.api.InventoryAvailabilityApi;
import com.minutemart.quickcommerce.inventory.internal.dto.FefoCandidate;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.repository.InventoryBatchRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockQueries;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class InventoryAvailabilityIntegrationTests {
    @Autowired private InventoryAvailabilityApi availability;
    @Autowired private StockLocations locations;
    @Autowired private InventoryBatchRepository batches;
    @Autowired private StockRepository stocks;
    @Autowired private StockQueries stockQueries;
    @Autowired private JdbcTemplate jdbc;

    private final UUID reference = UUID.randomUUID();
    private final UUID sku = UUID.randomUUID();

    @Test
    void availabilityIsScopedAndExcludesExpiredPacksBeforeReconciliation() {
        var today = InventoryDates.today();
        var warehouse = locations.resolve(StockLocationType.WAREHOUSE, reference);
        var store = locations.resolve(StockLocationType.STORE, reference);
        var missing = UUID.randomUUID();
        seed(warehouse, today.plusDays(2), 100, 20, 10);
        seed(warehouse, null, 5, 0, 0);
        seed(warehouse, today.minusDays(1), 200, 0, 0);
        seed(store, null, 12, 3, 1);

        var results = availability.warehouse(reference, Set.of(sku, missing));
        assertThat(results.get(sku).availableQuantity()).isEqualTo(75L);
        assertThat(results.get(missing).availableQuantity()).isEqualTo(0L);
        assertThat(availability.store(reference, sku).availableQuantity()).isEqualTo(8L);
        assertThat(availability.warehouse(UUID.randomUUID(), sku).availableQuantity()).isEqualTo(0L);
    }

    @Test
    void fefoIncludesExpiryDayAndSkipsExhaustedOrExpiredBins() {
        var date = LocalDate.of(2030, 2, 1);
        var location = locations.resolve(StockLocationType.STORE, reference);
        var undated = seed(location, null, 9, 0, 0);
        var later = seed(location, date.plusDays(2), 5, 1, 1);
        var lastDay = seed(location, date, 8, 0, 0);
        seed(location, date.minusDays(1), 5, 0, 0);
        seed(location, date.plusDays(1), 5, 3, 2);

        var candidates = stockQueries.fefo(location, sku, date);
        assertThat(candidates.stream().map(FefoCandidate::stockId).toList())
                .isEqualTo(List.of(lastDay, later, undated));
        assertThat(candidates.get(1).availableQuantity()).isEqualTo(3L);
    }

    @Test
    void expiryBlocksOnlyFreePacksAndDoesNotSelectTheSameBalanceTwice() {
        var cutoff = LocalDate.of(1900, 1, 2);
        var location = locations.resolve(StockLocationType.WAREHOUSE, reference);
        var id = seed(location, cutoff.minusDays(1), 100, 20, 10);
        var row = stocks.lockExpired(cutoff, 250).stream()
                .filter(stock -> stock.getId().equals(id)).findFirst().orElseThrow();
        row.blockExpiredRemainder();
        stocks.flush();
        assertThat(row.getOnHandQuantity()).isEqualTo(100L);
        assertThat(row.getReservedQuantity()).isEqualTo(20L);
        assertThat(row.getBlockedQuantity()).isEqualTo(80L);
        assertThat(stocks.lockExpired(cutoff, 250).stream().noneMatch(stock -> stock.getId().equals(id))).isTrue();
    }

    private UUID seed(UUID location, LocalDate expiry, long onHand, long reserved, long blocked) {
        var batch = UUID.randomUUID();
        var stock = UUID.randomUUID();
        batches.ensureBatch(batch, sku, UUID.randomUUID(), "TEST", null, expiry,
                BigDecimal.ONE, "INR", BigDecimal.ONE);
        stocks.ensureStock(stock, location, sku, batch, UUID.randomUUID());
        jdbc.update("""
                UPDATE inventory.stock SET on_hand_quantity = ?, reserved_quantity = ?, blocked_quantity = ?
                WHERE id = ?
                """, onHand, reserved, blocked, stock);
        return stock;
    }
}
