package com.minutemart.quickcommerce.store.internal.dto;

import java.util.List;

public record AssortmentPage(List<AssortmentResponse> items, int page, int size, long totalElements) {}
