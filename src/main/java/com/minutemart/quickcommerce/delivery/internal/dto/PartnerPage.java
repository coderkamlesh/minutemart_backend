package com.minutemart.quickcommerce.delivery.internal.dto;

import java.util.List;

public record PartnerPage(List<PartnerResponse> items, int page, int size, long total) {}
