package com.minutemart.quickcommerce.inventory.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record DispatchVolume(UUID binId, BigDecimal total) {}
