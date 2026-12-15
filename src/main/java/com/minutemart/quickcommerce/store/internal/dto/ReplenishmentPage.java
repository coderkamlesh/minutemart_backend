package com.minutemart.quickcommerce.store.internal.dto;

import java.util.List;

public record ReplenishmentPage(List<ReplenishmentSummary> requests, int page, int size, long totalElements) {}
