package com.minutemart.quickcommerce.pricing.internal.dto;

import java.util.List;

public record PricePage(List<PriceResponse> items, int page, int size, long totalElements) {
}
