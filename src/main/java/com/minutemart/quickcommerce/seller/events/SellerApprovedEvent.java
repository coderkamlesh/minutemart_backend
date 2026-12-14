package com.minutemart.quickcommerce.seller.events;

import java.time.Instant;
import java.util.UUID;

public record SellerApprovedEvent(UUID sellerId, UUID ownerAccountId, Instant approvedAt) {}
