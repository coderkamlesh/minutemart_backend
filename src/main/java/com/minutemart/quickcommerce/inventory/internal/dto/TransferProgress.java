package com.minutemart.quickcommerce.inventory.internal.dto;

import lombok.Builder;

@Builder
public record TransferProgress(TransferDemand demand, long pending, long reserved, long dispatched,
        long inTransit, long accepted, long damaged, long shortage) {}
