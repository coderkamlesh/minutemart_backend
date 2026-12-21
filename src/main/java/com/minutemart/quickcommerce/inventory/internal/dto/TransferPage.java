package com.minutemart.quickcommerce.inventory.internal.dto;

import java.util.List;

public record TransferPage(List<TransferSummary> transfers, int page, int size, long totalElements) {}
