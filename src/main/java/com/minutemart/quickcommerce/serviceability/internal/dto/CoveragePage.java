package com.minutemart.quickcommerce.serviceability.internal.dto;

import java.util.List;

public record CoveragePage(List<CoverageResponse> items, int page, int size, long totalElements) {
}
