package com.minutemart.quickcommerce.fulfillment.internal.dto;

import com.minutemart.quickcommerce.fulfillment.internal.enums.ReturnOutcome;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record ReturnInspectionRequest(@NotNull UUID operationId, @NotEmpty List<@Valid Line> lines) {
    public record Line(@NotNull UUID packageItemId, @NotNull ReturnOutcome outcome,
            @Min(1) long quantity, UUID binId) {}
}
