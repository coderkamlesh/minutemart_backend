package com.minutemart.quickcommerce.inventory.internal.dto;

import java.util.List;

public record TransitPage(List<TransitLine> lines, int page, int size, long totalElements) {}
