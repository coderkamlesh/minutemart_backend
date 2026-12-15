package com.minutemart.quickcommerce.store.internal.dto;

import jakarta.validation.constraints.NotNull;

public record StockLevels(@NotNull Long reorderLevel, @NotNull Long maximumStockLevel) {}
