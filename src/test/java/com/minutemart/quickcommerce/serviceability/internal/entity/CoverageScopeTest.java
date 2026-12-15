package com.minutemart.quickcommerce.serviceability.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CoverageScopeTest {
    private static final Instant NOW = Instant.parse("2029-12-01T00:00:00Z");
    private static final Instant LATER = Instant.parse("2029-12-02T00:00:00Z");

    @Test
    void advanceIncrementsRevisionAndTimestamp() {
        var scope = new CoverageScope();
        assertThat(scope.getRevision()).isZero();

        scope.advance(NOW);
        scope.advance(LATER);

        assertThat(scope.getRevision()).isEqualTo(2L);
        assertThat(scope.getUpdatedAt()).isEqualTo(LATER);
        assertThatThrownBy(() -> scope.advance(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
