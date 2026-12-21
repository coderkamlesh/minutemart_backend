package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.constraints.NotNull;

public record SellerClassification(@NotNull Boolean foodSupplier, @NotNull Boolean businessRegistrationRequired) {}
