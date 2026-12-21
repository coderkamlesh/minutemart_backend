package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateListingRequest(@NotNull UUID skuId, @NotNull @Valid ListingTerms terms) {}
