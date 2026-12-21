package com.minutemart.quickcommerce.promotion.internal.dto;

import java.util.List;

public record PromotionPage(List<PromotionResponse> items, int page, int size, long totalElements) {
}
