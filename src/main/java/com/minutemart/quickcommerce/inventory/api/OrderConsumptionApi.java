package com.minutemart.quickcommerce.inventory.api;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.Builder;

/** One irreversible physical removal for a fully scanned, confirmed order. */
public interface OrderConsumptionApi {
    @Builder
    record Removal(UUID storeId, UUID orderId, UUID reservationId, UUID taskId, UUID operationId,
                   UUID actorId, String authorizedRole, Instant deadline, Map<UUID, Long> packsByAllocation) {
        public Removal {
            Objects.requireNonNull(storeId);
            Objects.requireNonNull(orderId);
            Objects.requireNonNull(reservationId);
            Objects.requireNonNull(taskId);
            Objects.requireNonNull(operationId);
            Objects.requireNonNull(actorId);
            Objects.requireNonNull(authorizedRole);
            Objects.requireNonNull(deadline);
            packsByAllocation = Map.copyOf(packsByAllocation);
        }
    }

    enum Result { CONSUMED, REJECTED }

    /** Replaying a committed removal is safe even after its deadline. */
    Result consume(Removal removal);
}
