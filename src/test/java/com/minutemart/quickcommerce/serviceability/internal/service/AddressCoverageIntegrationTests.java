package com.minutemart.quickcommerce.serviceability.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.minutemart.quickcommerce.serviceability.api.ServiceabilityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import com.minutemart.quickcommerce.serviceability.internal.dto.CreateCoverageRequest;
import java.time.DayOfWeek;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class AddressCoverageIntegrationTests {
    @Autowired private CoverageService coverage;
    @Autowired private ServiceabilityApi serviceability;
    @Autowired private NamedParameterJdbcTemplate db;

    private final UUID actor = UUID.randomUUID();
    private final UUID customer = UUID.randomUUID();
    private final UUID address = UUID.randomUUID();
    private final String postal = Integer.toString(ThreadLocalRandom.current().nextInt(100000, 1000000));

    @Test
    void ownedAddressSkipsClosedStoresAndBreaksPriorityTiesByDatabaseUuidOrder() {
        db.update("""
                INSERT INTO customer.customer (id, account_id, first_name, date_of_birth, created_at, updated_at)
                VALUES (:customer, :actor, 'Fixture', DATE '1990-01-01', now(), now())
                """,
                new MapSqlParameterSource("customer", customer)
                        .addValue("actor", actor));
        db.update("""
                INSERT INTO customer.customer_address (id, customer_id, label, recipient_name, recipient_phone,
                    address_line_1, city, state, postal_code, latitude, longitude, created_at, updated_at)
                VALUES (:address, :customer, 'HOME', 'Fixture', '+919000000000', 'Test', 'Test', 'Test', :postal, 20, 75, now(), now())
                """,
                new MapSqlParameterSource("address", address)
                        .addValue("customer", customer)
                        .addValue("postal", postal));

        for (int i = 0; i < 12; i++) {
            addStore(UUID.randomUUID(), 1, false);
        }
        var first = new UUID(1L, UUID.randomUUID().getLeastSignificantBits());
        var second = new UUID(Long.MIN_VALUE, UUID.randomUUID().getLeastSignificantBits());
        addStore(second, 2, true);
        addStore(first, 2, true);

        assertThat(serviceability.resolve(UUID.randomUUID(), address).outcome())
                .isEqualTo(ServiceabilityOutcome.INVALID_ADDRESS);
        var decision = serviceability.resolve(customer, address);
        assertThat(decision.storeId()).isEqualTo(first);
        assertThat(decision.coverageRevision()).isEqualTo(14L);
    }

    private void addStore(UUID id, int priority, boolean open) {
        db.update("""
                INSERT INTO store.dark_store (id, code, replenishment_warehouse_id, timezone, accepting_orders,
                    name, address, city, state, postal_code, latitude, longitude, storage_capacity_m3, status,
                    created_by, updated_by, created_at, updated_at, version)
                VALUES (:id, :code, :warehouse, 'Asia/Kolkata', true, 'Fixture', 'Test', 'Test', 'Test', :postal, 20, 75, 100,
                    'ACTIVE', :actor, :actor, now(), now(), 0)
                """,
                new MapSqlParameterSource("id", id)
                        .addValue("code", id.toString().replace("-", "").toUpperCase(java.util.Locale.ROOT))
                        .addValue("warehouse", UUID.randomUUID())
                        .addValue("postal", postal)
                        .addValue("actor", actor));
        for (var day : DayOfWeek.values()) {
            db.update("""
                    INSERT INTO store.store_operating_hour (id, store_id, day_of_week, is_closed, is_24_hours,
                        closes_next_day, created_by, updated_by, created_at, updated_at, version)
                    VALUES (:hour, :store, :day, :closed, :open, false, :actor, :actor, now(), now(), 0)
                    """,
                    new MapSqlParameterSource("hour", UUID.randomUUID())
                            .addValue("store", id)
                            .addValue("day", day.name())
                            .addValue("closed", !open)
                            .addValue("open", open)
                            .addValue("actor", actor));
        }
        coverage.create(new CreateCoverageRequest("IN", postal, id, priority), actor);
    }
}
