package com.minutemart.quickcommerce.inventory.internal.dto;

import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;

/** Read-only candidate. Recheck the balance and expiry under the stock lock before allocation. */
@Builder
public record FefoCandidate(UUID stockId, UUID batchId, UUID binId, LocalDate expiryDate, long availableQuantity) {}
