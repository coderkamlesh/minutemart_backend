package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.seller.api.PreparePurchaseCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

public record CreatePurchaseOrderRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "[A-Za-z0-9._:-]+") String idempotencyKey,
        @NotNull UUID sellerId,
        @NotNull Instant expectedDeliveryAt,
        @NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Line> lines) {

    @Builder
    public record Line(@NotNull UUID listingId, @NotNull UUID skuId, @NotNull Long listingVersion,
            @Positive int orderedQuantity,
            @NotNull @Positive @Digits(integer = 14, fraction = 2) BigDecimal expectedUnitPrice) {

        private PreparePurchaseCommand.Line toCommand() {
            return new PreparePurchaseCommand.Line(listingId, skuId, listingVersion, orderedQuantity, expectedUnitPrice);
        }
    }

    public PreparePurchaseCommand toCommand() {
        return new PreparePurchaseCommand(sellerId, lines.stream().map(Line::toCommand).toList());
    }
}
