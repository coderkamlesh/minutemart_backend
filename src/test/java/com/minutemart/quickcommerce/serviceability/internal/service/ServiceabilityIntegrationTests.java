package com.minutemart.quickcommerce.serviceability.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

import com.minutemart.quickcommerce.customer.api.CustomerAddressApi;
import com.minutemart.quickcommerce.customer.api.CustomerAddressSnapshot;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import com.minutemart.quickcommerce.serviceability.internal.dto.CoverageResponse;
import com.minutemart.quickcommerce.serviceability.internal.dto.CreateCoverageRequest;
import com.minutemart.quickcommerce.serviceability.internal.dto.UpdateCoverageRequest;
import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import com.minutemart.quickcommerce.serviceability.internal.enums.ServiceabilityErrorCode;
import com.minutemart.quickcommerce.serviceability.internal.exception.ServiceabilityException;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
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
class ServiceabilityIntegrationTests {
    @Autowired private CoverageService coverage;
    @Autowired private ServiceabilityApi serviceability;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoSpyBean private StoreOperationsApi stores;
    @MockitoSpyBean private CustomerAddressApi addresses;

    private final UUID storeA = UUID.randomUUID();
    private final UUID storeB = UUID.randomUUID();
    private final UUID customer = UUID.randomUUID();
    private final UUID address = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();
    private final String postal = randomPostal("5");
    private final String otherPostal = randomPostal("6");

    @BeforeEach
    void references() {
        doReturn(true).when(stores).exists(storeA);
        doReturn(true).when(stores).exists(storeB);
        doReturn(Set.of(storeA, storeB)).when(stores).acceptingStoreIds(Set.of(storeA, storeB));
        doReturn(Set.of(storeA)).when(stores).acceptingStoreIds(Set.of(storeA));
        stubAddress(address, postal);
    }

    @AfterEach
    void cleanup() {
        db.update("DELETE FROM serviceability.store_coverage WHERE store_id IN (:storeA, :storeB)",
                new MapSqlParameterSource("storeA", storeA)
                        .addValue("storeB", storeB));
        db.update("DELETE FROM serviceability.coverage_scope s WHERE s.country_code = 'IN' "
                        + "AND s.postal_code IN (:postal, :otherPostal) AND NOT EXISTS ("
                        + "SELECT 1 FROM serviceability.store_coverage c WHERE c.scope_id = s.id)",
                new MapSqlParameterSource("postal", postal)
                        .addValue("otherPostal", otherPostal));
    }

    @Test
    void resolvesRankedStoreAndFallsBackWhenPreferredStoreStopsAcceptingOrders() {
        var preferred = create(storeB, 1);
        var fallback = create(storeA, 2);
        assertThat(fallback.coverageRevision()).isEqualTo(2L);

        var decision = serviceability.resolve(customer, address);
        assertThat(decision.outcome()).isEqualTo(ServiceabilityOutcome.SERVICEABLE);
        assertThat(decision.storeId()).isEqualTo(storeB);
        assertThat(decision.addressId()).isEqualTo(address);
        assertThat(decision.countryCode()).isEqualTo("IN");
        assertThat(decision.postalCode()).isEqualTo(postal);
        assertThat(decision.coverageRevision()).isEqualTo(2L);
        assertThat(decision.decisionTime()).isNotNull();

        doReturn(Set.of(storeA)).when(stores).acceptingStoreIds(Set.of(storeA, storeB));
        assertThat(serviceability.resolve(customer, address).storeId()).isEqualTo(storeA);

        doReturn(Set.of()).when(stores).acceptingStoreIds(Set.of(storeA, storeB));
        doReturn(Set.of()).when(stores).acceptingStoreIds(Set.of(storeA));
        var closed = serviceability.resolve(customer, address);
        assertThat(closed.outcome()).isEqualTo(ServiceabilityOutcome.TEMPORARILY_CLOSED);
        assertThat(closed.storeId()).isNull();
        assertThat(closed.coverageRevision()).isEqualTo(2L);

        assertThat(coverage.deactivate(preferred.id(), preferred.version(), actor).status())
                .isEqualTo(CoverageStatus.INACTIVE);
        assertThat(serviceability.resolve(customer, address).outcome())
                .isEqualTo(ServiceabilityOutcome.TEMPORARILY_CLOSED);

        var inactive = coverage.deactivate(fallback.id(), fallback.version(), actor);
        var uncovered = serviceability.resolve(customer, address);
        assertThat(uncovered.outcome()).isEqualTo(ServiceabilityOutcome.UNCOVERED);
        assertThat(uncovered.storeId()).isNull();
        assertThat(uncovered.coverageRevision()).isEqualTo(4L);

        doReturn(Set.of(storeA)).when(stores).acceptingStoreIds(Set.of(storeA));
        var reactivated = coverage.activate(fallback.id(), inactive.version(), actor);
        assertThat(reactivated.coverageRevision()).isEqualTo(5L);
        assertThat(serviceability.resolve(customer, address).storeId()).isEqualTo(storeA);
    }

    @Test
    void validatesAddressOwnershipFormatCoverageAndCurrencyFreeScope() {
        create(storeA, 1);
        UUID formattedId = UUID.randomUUID();
        doReturn(Optional.of(CustomerAddressSnapshot.builder()
                .id(formattedId).customerId(customer).countryCode(" in ").postalCode(" " + postal + " ").build()))
                .when(addresses).findAddress(customer, formattedId);
        assertThat(serviceability.resolve(customer, formattedId).outcome())
                .isEqualTo(ServiceabilityOutcome.SERVICEABLE);

        UUID foreignId = UUID.randomUUID();
        doReturn(Optional.of(snapshot(foreignId, "US", postal)))
                .when(addresses).findAddress(customer, foreignId);
        assertThat(serviceability.resolve(customer, foreignId).outcome())
                .isEqualTo(ServiceabilityOutcome.INVALID_ADDRESS);

        UUID malformedId = UUID.randomUUID();
        doReturn(Optional.of(snapshot(malformedId, "IN", "012345")))
                .when(addresses).findAddress(customer, malformedId);
        assertThat(serviceability.resolve(customer, malformedId).outcome())
                .isEqualTo(ServiceabilityOutcome.INVALID_ADDRESS);

        UUID missingId = UUID.randomUUID();
        doReturn(Optional.empty()).when(addresses).findAddress(customer, missingId);
        assertThat(serviceability.resolve(customer, missingId).outcome())
                .isEqualTo(ServiceabilityOutcome.INVALID_ADDRESS);

        UUID uncoveredId = UUID.randomUUID();
        doReturn(Optional.of(snapshot(uncoveredId, "IN", otherPostal)))
                .when(addresses).findAddress(customer, uncoveredId);
        var uncovered = serviceability.resolve(customer, uncoveredId);
        assertThat(uncovered.outcome()).isEqualTo(ServiceabilityOutcome.UNCOVERED);
        assertThat(uncovered.storeId()).isNull();
        assertThat(uncovered.coverageRevision()).isNull();
        assertThat(uncovered.postalCode()).isEqualTo(otherPostal);

        assertThat(serviceability.resolve(null, address).outcome())
                .isEqualTo(ServiceabilityOutcome.INVALID_ADDRESS);
        assertThat(serviceability.resolve(customer, null).outcome())
                .isEqualTo(ServiceabilityOutcome.INVALID_ADDRESS);
    }

    @Test
    void createValidatesRulesStoreExistenceAndDuplicates() {
        assertConflict(() -> coverage.create(new CreateCoverageRequest("US", postal, storeA, 1), actor),
                ServiceabilityErrorCode.COVERAGE_INVALID, HttpStatus.BAD_REQUEST);
        assertConflict(() -> coverage.create(new CreateCoverageRequest("IN", "012345", storeA, 1), actor),
                ServiceabilityErrorCode.COVERAGE_INVALID, HttpStatus.BAD_REQUEST);
        assertConflict(() -> coverage.create(new CreateCoverageRequest("IN", postal, storeA, 0), actor),
                ServiceabilityErrorCode.COVERAGE_INVALID, HttpStatus.BAD_REQUEST);

        UUID missingStore = UUID.randomUUID();
        doReturn(false).when(stores).exists(missingStore);
        assertConflict(() -> coverage.create(new CreateCoverageRequest("IN", postal, missingStore, 1), actor),
                ServiceabilityErrorCode.COVERAGE_STORE_NOT_FOUND, HttpStatus.NOT_FOUND);

        var created = create(storeA, 5);
        assertConflict(() -> create(storeA, 6), ServiceabilityErrorCode.COVERAGE_DUPLICATE,
                HttpStatus.CONFLICT);
        assertThat(coverage.get(created.id()).coverageRevision()).isEqualTo(1L);

        assertConflict(() -> coverage.get(UUID.randomUUID()), ServiceabilityErrorCode.COVERAGE_NOT_FOUND,
                HttpStatus.NOT_FOUND);
    }

    @Test
    void priorityAndStateChangesAdvanceRevisionAndGuardVersions() {
        var high = create(storeA, 2);
        var low = create(storeB, 1);

        var page = coverage.list(null, postal, null, null, 0, 20);
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.items()).extracting(CoverageResponse::id)
                .containsExactly(low.id(), high.id());
        assertThat(page.items()).allSatisfy(item -> assertThat(item.coverageRevision()).isEqualTo(2L));
        assertThat(coverage.list("IN", postal, storeA, CoverageStatus.ACTIVE, 0, 20).items()).hasSize(1);
        assertConflict(() -> coverage.list(null, null, null, null, 0, 101),
                ServiceabilityErrorCode.COVERAGE_PAGE_INVALID, HttpStatus.BAD_REQUEST);

        var updated = coverage.updatePriority(high.id(), high.version(), new UpdateCoverageRequest(3), actor);
        assertThat(updated.priority()).isEqualTo(3);
        assertThat(updated.version()).isEqualTo(1L);
        assertThat(updated.coverageRevision()).isEqualTo(3L);
        assertConflict(() -> coverage.updatePriority(high.id(), high.version(),
                        new UpdateCoverageRequest(4), actor),
                ServiceabilityErrorCode.COVERAGE_VERSION_CONFLICT, HttpStatus.CONFLICT);

        var deactivated = coverage.deactivate(low.id(), low.version(), actor);
        assertThat(deactivated.status()).isEqualTo(CoverageStatus.INACTIVE);
        assertThat(deactivated.coverageRevision()).isEqualTo(4L);
        assertConflict(() -> coverage.deactivate(low.id(), deactivated.version(), actor),
                ServiceabilityErrorCode.COVERAGE_STATE_CONFLICT, HttpStatus.CONFLICT);
        assertThat(coverage.activate(low.id(), deactivated.version(), actor).coverageRevision())
                .isEqualTo(5L);

        assertConflict(() -> coverage.updatePriority(high.id(), updated.version(),
                        new UpdateCoverageRequest(null), actor),
                ServiceabilityErrorCode.COVERAGE_INVALID, HttpStatus.BAD_REQUEST);
        assertThat(coverage.list(null, postal, null, CoverageStatus.INACTIVE, 0, 20).totalElements()).isZero();
    }

    @Test
    void unchangedPriorityPreservesBothVersionsAndStillChecksStaleWrites() {
        var row = create(storeA, 2);
        var same = coverage.updatePriority(row.id(), row.version(), new UpdateCoverageRequest(2), UUID.randomUUID());
        assertThat(same.version()).isEqualTo(row.version());
        assertThat(same.updatedBy()).isEqualTo(actor);
        assertThat(same.coverageRevision()).isEqualTo(row.coverageRevision());
        assertThat(coverage.get(row.id()).version()).isEqualTo(row.version());
        assertThat(serviceability.resolve(customer, address).coverageRevision()).isEqualTo(1L);
        assertConflict(() -> coverage.updatePriority(row.id(), row.version() + 1,
                        new UpdateCoverageRequest(2), actor),
                ServiceabilityErrorCode.COVERAGE_VERSION_CONFLICT, HttpStatus.CONFLICT);
    }

    @Test
    void resolvedStoreAndRevisionStayPairedWhilePrioritiesChange() throws Exception {
        var row = create(storeA, 1);
        create(storeB, 2);
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var writer = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                var current = row;
                for (int i = 0; i < 12; i++) {
                    current = coverage.updatePriority(row.id(), current.version(),
                            new UpdateCoverageRequest(i % 2 == 0 ? 3 : 1), actor);
                }
                return current.coverageRevision();
            });
            var reader = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                for (int i = 0; i < 24; i++) {
                    var result = serviceability.resolve(customer, address);
                    assertThat(result.storeId()).isEqualTo(result.coverageRevision() % 2 == 0 ? storeA : storeB);
                }
                return true;
            });
            assertThat(writer.get(20, TimeUnit.SECONDS)).isEqualTo(14L);
            assertThat(reader.get(20, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void concurrentCreateOfSameMappingOnlyOneSucceeds() throws Exception {
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attemptCreate(barrier));
            var second = pool.submit(() -> attemptCreate(barrier));
            assertThat(first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS)).isEqualTo(1);
        }

        assertThat(db.queryForObject("SELECT revision FROM serviceability.coverage_scope "
                        + "WHERE country_code = 'IN' AND postal_code = :postal",
                new MapSqlParameterSource("postal", postal), Long.class)).isEqualTo(1L);
        assertThat(db.queryForObject("SELECT count(*) FROM serviceability.store_coverage "
                        + "WHERE country_code = 'IN' AND postal_code = :postal",
                new MapSqlParameterSource("postal", postal), Long.class)).isEqualTo(1L);
    }

    private int attemptCreate(CyclicBarrier barrier) throws Exception {
        barrier.await(10, TimeUnit.SECONDS);
        try {
            create(storeA, 1);
            return 1;
        } catch (ServiceabilityException duplicate) {
            assertThat(duplicate.getCode()).isEqualTo(ServiceabilityErrorCode.COVERAGE_DUPLICATE);
            return 0;
        }
    }

    private CoverageResponse create(UUID storeId, int priority) {
        return coverage.create(new CreateCoverageRequest("IN", postal, storeId, priority), actor);
    }

    private void stubAddress(UUID addressId, String postalCode) {
        doReturn(Optional.of(snapshot(addressId, "IN", postalCode)))
                .when(addresses).findAddress(customer, addressId);
    }

    private CustomerAddressSnapshot snapshot(UUID addressId, String countryCode, String postalCode) {
        return CustomerAddressSnapshot.builder()
                .id(addressId)
                .customerId(customer)
                .countryCode(countryCode)
                .postalCode(postalCode)
                .build();
    }

    private static String randomPostal(String prefix) {
        return prefix + String.format("%05d", ThreadLocalRandom.current().nextInt(100000));
    }

    private static void assertConflict(ThrowingCallable call, ServiceabilityErrorCode code, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ServiceabilityException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(code);
            assertThat(ex.getStatus()).isEqualTo(status);
        });
    }
}
