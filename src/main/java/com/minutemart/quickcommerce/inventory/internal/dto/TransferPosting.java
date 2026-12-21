package com.minutemart.quickcommerce.inventory.internal.dto;

import java.util.UUID;

public record TransferPosting(UUID postingId, boolean created, TransferDetails details) {}
