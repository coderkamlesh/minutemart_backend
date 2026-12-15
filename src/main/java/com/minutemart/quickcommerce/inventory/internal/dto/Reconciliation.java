package com.minutemart.quickcommerce.inventory.internal.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class Reconciliation {
    private Reconciliation() {}

    public record Run(UUID id, String status, int issueCount, OffsetDateTime startedAt, OffsetDateTime completedAt) {}
    public record Issue(UUID id, String category, UUID resourceId, String severity, String status,
                        BigDecimal expectedValue, BigDecimal actualValue, String resolution) {}
    public record Difference(String category, UUID resourceId, BigDecimal expectedValue, BigDecimal actualValue) {
        public boolean mismatch() {
            return expectedValue.compareTo(actualValue) != 0;
        }
    }
}
