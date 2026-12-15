package com.minutemart.quickcommerce.inventory.internal.service;

import java.time.LocalDate;
import java.time.ZoneId;

final class InventoryDates {
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private InventoryDates() {}

    static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    static boolean expired(LocalDate expiry, LocalDate today) {
        return expiry != null && expiry.isBefore(today);
    }
}
