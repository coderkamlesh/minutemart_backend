package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.OperatingWindow;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.WindowMode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import org.springframework.http.HttpStatus;

record StoreCalendar(Map<DayOfWeek, OperatingWindow> week, Map<LocalDate, OperatingWindow> exceptions) {
    void validate() {
        requireWeek();
        week.forEach((day, window) -> checkOverlap(window, week.get(day.plus(1))));
        exceptions.forEach((date, window) -> {
            var tomorrow = date.plusDays(1);
            if (!exceptions.containsKey(tomorrow)) {
                checkOverlap(window, week.get(tomorrow.getDayOfWeek()));
            }
        });
    }

    void requireWeek() {
        if (week.size() != 7) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STORE_WEEK_REQUIRED);
        }
    }

    private static void checkOverlap(OperatingWindow first, OperatingWindow next) {
        if (next.mode() == WindowMode.CLOSED) {
            return;
        }
        LocalTime start = next.mode() == WindowMode.ALL_DAY ? LocalTime.MIDNIGHT : next.opensAt();
        if (first.carriesInto(start)) {
            throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.STORE_HOURS_OVERLAP);
        }
    }

    boolean openAt(LocalDateTime local) {
        if (week.size() != 7) {
            return false;
        }
        var date = local.toLocalDate();
        var time = local.toLocalTime();
        var override = exceptions.get(date);
        // A date exception replaces the entire local day, including yesterday's carryover.
        if (override != null) {
            return override.containsStartDay(time);
        }
        var yesterday = date.minusDays(1);
        var previous = exceptions.getOrDefault(yesterday, week.get(yesterday.getDayOfWeek()));
        return week.get(date.getDayOfWeek()).containsStartDay(time) || previous.carriesInto(time);
    }
}
