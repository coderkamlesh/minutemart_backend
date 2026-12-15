package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.dto.OperatingWindow;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "store_operating_hour", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreOperatingHour extends ScheduleWindow {
    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false, updatable = false, length = 9)
    private DayOfWeek dayOfWeek;

    public StoreOperatingHour(UUID storeId, DayOfWeek dayOfWeek) {
        super(storeId);
        this.dayOfWeek = dayOfWeek;
    }

    public void update(OperatingWindow details, UUID actor) {
        apply(details, actor);
    }
}
