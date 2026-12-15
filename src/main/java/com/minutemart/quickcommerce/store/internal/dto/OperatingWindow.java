package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.WindowMode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import org.springframework.http.HttpStatus;

public record OperatingWindow(@NotNull WindowMode mode, LocalTime opensAt, LocalTime closesAt) {
    public void validate() {
        boolean valid = switch (mode) {
            case CLOSED, ALL_DAY -> opensAt == null && closesAt == null;
            case OPEN, OVERNIGHT -> opensAt != null && closesAt != null
                    && opensAt.getNano() == 0 && closesAt.getNano() == 0
                    && (mode == WindowMode.OPEN ? opensAt.isBefore(closesAt) : opensAt.isAfter(closesAt));
        };
        if (!valid) {
            throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.STORE_WINDOW_INVALID);
        }
    }

    public boolean containsStartDay(LocalTime time) {
        return switch (mode) {
            case ALL_DAY -> true;
            case CLOSED -> false;
            case OPEN -> !time.isBefore(opensAt) && time.isBefore(closesAt);
            case OVERNIGHT -> !time.isBefore(opensAt);
        };
    }

    public boolean carriesInto(LocalTime time) {
        return mode == WindowMode.OVERNIGHT && time.isBefore(closesAt);
    }
}
