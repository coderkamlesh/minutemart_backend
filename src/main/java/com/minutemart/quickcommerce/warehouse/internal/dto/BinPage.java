package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record BinPage(List<BinResponse> bins, int page, int size, long totalElements) {
}
