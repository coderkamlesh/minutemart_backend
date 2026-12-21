package com.minutemart.quickcommerce.serviceability.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import com.minutemart.quickcommerce.serviceability.internal.enums.ServiceabilityErrorCode;
import com.minutemart.quickcommerce.serviceability.internal.exception.ServiceabilityException;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class StoreCoverageTest {
    private static final Instant NOW = Instant.parse("2029-12-01T00:00:00Z");
    private static final Instant LATER = Instant.parse("2029-12-02T00:00:00Z");
    private final UUID scope = UUID.randomUUID();
    private final UUID store = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();

    private StoreCoverage coverage(String country, String postal, Integer priority) {
        return new StoreCoverage(scope, country, postal, store, priority, actor, NOW);
    }

    @Test
    void createsActiveNormalizedMapping() {
        var row = coverage(" in ", " 380001 ", 7);

        assertThat(row.getScopeId()).isEqualTo(scope);
        assertThat(row.getCountryCode()).isEqualTo("IN");
        assertThat(row.getPostalCode()).isEqualTo("380001");
        assertThat(row.getStoreId()).isEqualTo(store);
        assertThat(row.getPriority()).isEqualTo(7);
        assertThat(row.getStatus()).isEqualTo(CoverageStatus.ACTIVE);
        assertThat(row.getCreatedBy()).isEqualTo(actor);
        assertThat(row.getUpdatedBy()).isEqualTo(actor);
        assertThat(row.getCreatedAt()).isEqualTo(NOW);
        assertThat(row.getUpdatedAt()).isEqualTo(NOW);
        assertThat(row.getVersion()).isZero();
    }

    @Test
    void rejectsInvalidCountryPostalPriorityAndReferences() {
        assertInvalid(() -> coverage("US", "380001", 1));
        assertInvalid(() -> coverage("", "380001", 1));
        assertInvalid(() -> coverage("IN", null, 1));
        assertInvalid(() -> coverage("IN", "012345", 1));
        assertInvalid(() -> coverage("IN", "38000", 1));
        assertInvalid(() -> coverage("IN", "380001", null));
        assertInvalid(() -> coverage("IN", "380001", 0));
        assertInvalid(() -> coverage("IN", "380001", 1001));
        assertInvalid(() -> new StoreCoverage(null, "IN", "380001", store, 1, actor, NOW));
        assertInvalid(() -> new StoreCoverage(scope, "IN", "380001", null, 1, actor, NOW));
        assertInvalid(() -> new StoreCoverage(scope, "IN", "380001", store, 1, null, NOW));
        assertInvalid(() -> new StoreCoverage(scope, "IN", "380001", store, 1, actor, null));
        assertInvalid(() -> StoreCoverage.normalizeCountryCode(null));
        assertInvalid(() -> StoreCoverage.normalizePostalCode(" "));
        assertInvalid(() -> StoreCoverage.requirePriority(1001));
    }

    @Test
    void priorityChangesAndStateTransitionsAreGuarded() {
        var row = coverage("IN", "380001", 2);
        var other = UUID.randomUUID();

        row.changePriority(10, other, LATER);
        assertThat(row.getPriority()).isEqualTo(10);
        assertThat(row.getUpdatedBy()).isEqualTo(other);
        assertThat(row.getUpdatedAt()).isEqualTo(LATER);

        assertInvalid(() -> row.changePriority(0, other, LATER));
        assertInvalid(() -> row.changePriority(5, null, LATER));

        row.deactivate(other, LATER);
        assertThat(row.getStatus()).isEqualTo(CoverageStatus.INACTIVE);
        assertConflict(() -> row.deactivate(other, LATER), ServiceabilityErrorCode.COVERAGE_STATE_CONFLICT,
                HttpStatus.CONFLICT);
        assertInvalid(() -> row.deactivate(null, LATER));

        row.activate(actor, LATER);
        assertThat(row.getStatus()).isEqualTo(CoverageStatus.ACTIVE);
        assertConflict(() -> row.activate(actor, LATER), ServiceabilityErrorCode.COVERAGE_STATE_CONFLICT,
                HttpStatus.CONFLICT);
    }

    @Test
    void staleVersionIsAConflict() {
        var row = coverage("IN", "380001", 1);
        row.requireVersion(0);
        assertConflict(() -> row.requireVersion(1), ServiceabilityErrorCode.COVERAGE_VERSION_CONFLICT,
                HttpStatus.CONFLICT);
    }

    private static void assertInvalid(ThrowingCallable call) {
        assertConflict(call, ServiceabilityErrorCode.COVERAGE_INVALID, HttpStatus.BAD_REQUEST);
    }

    private static void assertConflict(ThrowingCallable call, ServiceabilityErrorCode code, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ServiceabilityException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(code);
            assertThat(ex.getStatus()).isEqualTo(status);
        });
    }
}
