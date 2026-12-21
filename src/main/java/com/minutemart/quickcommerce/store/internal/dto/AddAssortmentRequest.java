package com.minutemart.quickcommerce.store.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AddAssortmentRequest(@NotNull UUID skuId, @NotNull @Valid StockLevels levels) {}
