package com.minutemart.quickcommerce.cart.internal.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SetCartAddressRequest(@NotNull UUID addressId, boolean replace) {
}
