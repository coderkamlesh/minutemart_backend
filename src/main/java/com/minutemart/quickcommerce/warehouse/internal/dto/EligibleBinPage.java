package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record EligibleBinPage(List<EligibleBin> bins, int page, int size, long totalElements) {
}
