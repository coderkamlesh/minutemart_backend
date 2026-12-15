package com.minutemart.quickcommerce.store.internal.dto;

import lombok.Builder;

@Builder
public record OrderIntake(long storeVersion, boolean acceptingOrders, boolean openNow,
        boolean eligible, String timezone) {}
