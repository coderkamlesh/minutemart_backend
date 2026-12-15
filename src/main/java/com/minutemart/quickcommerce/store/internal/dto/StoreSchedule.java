package com.minutemart.quickcommerce.store.internal.dto;

import java.time.LocalDate;
import java.util.List;

public record StoreSchedule(long storeVersion, String timezone, List<WeeklyHours.Day> days,
        List<ExceptionDay> exceptions) {
    public record ExceptionDay(LocalDate date, OperatingWindow window, String reason) {}
}
