package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.enums.AdjustmentReason;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

public final class StockAudit {
    private StockAudit() {}

    public record Count(@NotBlank @Size(max = 100) String idempotencyKey, UUID binId) {}
    public record Reading(@NotNull UUID stockId, @NotNull @Min(0) Long quantity) {}
    public record Readings(@NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Reading> lines) {}
    public record Decision(@NotBlank @Size(max = 500) String reason) {}
    @Builder
    public record Adjustment(@NotBlank @Size(max = 100) String idempotencyKey, @NotNull UUID stockId,
                             long quantityDelta, @NotNull AdjustmentReason reasonType,
                             @NotBlank @Size(max = 500) String reason) {}
    public record Header(UUID id, String status, UUID requestedBy, long version) {}
    public record Balance(UUID stockId, UUID skuId, UUID binId, UUID batchId, long expectedQuantity,
                          Long countedQuantity, Long variance, long stockVersion) {}
    public record Change(UUID stockId, long stockVersion, long quantityDelta, String reasonType, String reason) {}
    public record Detail(Header header, List<Balance> items, List<Change> adjustments) {}
    public record History(long version, String action, String previousStatus, String newStatus,
                          UUID actor, String reason, OffsetDateTime occurredAt) {}
}
