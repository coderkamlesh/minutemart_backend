package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.dto.OperatingWindow;
import com.minutemart.quickcommerce.store.internal.enums.WindowMode;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

@MappedSuperclass
abstract class ScheduleWindow {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "opens_at")
    private LocalTime opensAt;

    @Column(name = "closes_at")
    private LocalTime closesAt;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    @Column(name = "is_24_hours", nullable = false)
    private boolean allDay;

    @Column(name = "closes_next_day", nullable = false)
    private boolean overnight;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected ScheduleWindow() {}

    ScheduleWindow(UUID storeId) {
        this.storeId = storeId;
    }

    public UUID getStoreId() {
        return storeId;
    }

    public OperatingWindow window() {
        var mode = closed ? WindowMode.CLOSED : allDay ? WindowMode.ALL_DAY
                : overnight ? WindowMode.OVERNIGHT : WindowMode.OPEN;
        return new OperatingWindow(mode, opensAt, closesAt);
    }

    void apply(OperatingWindow window, UUID actor) {
        window.validate();
        opensAt = window.opensAt();
        closesAt = window.closesAt();
        closed = window.mode() == WindowMode.CLOSED;
        allDay = window.mode() == WindowMode.ALL_DAY;
        overnight = window.mode() == WindowMode.OVERNIGHT;
        updatedBy = actor;
        updatedAt = Instant.now();
        if (createdAt == null) {
            createdAt = updatedAt;
            createdBy = actor;
        }
    }
}
