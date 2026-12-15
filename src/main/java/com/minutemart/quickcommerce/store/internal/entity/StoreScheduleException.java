package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.dto.ScheduleOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "store_schedule_exception", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreScheduleException extends ScheduleWindow {
    @Column(name = "exception_date", nullable = false, updatable = false)
    private LocalDate exceptionDate;

    @Column(nullable = false, length = 500)
    private String reason;

    public StoreScheduleException(UUID storeId, LocalDate exceptionDate) {
        super(storeId);
        this.exceptionDate = exceptionDate;
    }

    public void update(ScheduleOverride details, UUID actor) {
        apply(details.window(), actor);
        reason = details.reason().strip();
    }
}
