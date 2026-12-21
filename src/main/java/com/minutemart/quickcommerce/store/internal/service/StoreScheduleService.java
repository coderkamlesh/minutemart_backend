package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.ScheduleOverride;
import com.minutemart.quickcommerce.store.internal.dto.StoreSchedule;
import com.minutemart.quickcommerce.store.internal.dto.WeeklyHours;
import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.entity.StoreOperatingHour;
import com.minutemart.quickcommerce.store.internal.entity.StoreScheduleException;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.DarkStoreRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreOperatingHourRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreScheduleExceptionRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class StoreScheduleService {
    private final StoreLocations locations;
    private final StoreSchedules schedules;
    private final DarkStoreRepository stores;
    private final StoreOperatingHourRepository hours;
    private final StoreScheduleExceptionRepository exceptions;

    public StoreSchedule get(UUID id) {
        var store = locations.lock(id);
        return schedules.load(store, true).response(store);
    }

    public StoreSchedule replaceWeek(UUID id, long version, WeeklyHours request, UUID actor) {
        var store = current(id, version);
        var snapshot = schedules.load(store, true);
        var seen = EnumSet.noneOf(DayOfWeek.class);
        for (var day : request.days()) {
            if (!seen.add(day.dayOfWeek())) {
                throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.STORE_WEEK_INVALID);
            }
            var row = snapshot.week().computeIfAbsent(day.dayOfWeek(), key -> new StoreOperatingHour(id, key));
            row.update(day.window(), actor);
        }
        snapshot.calendar().validate();
        snapshot.week().values().forEach(hours::save);
        return finish(store, snapshot, actor);
    }

    public StoreSchedule setException(UUID id, long version, LocalDate date, ScheduleOverride request, UUID actor) {
        var store = current(id, version);
        var snapshot = editable(store, date);
        var row = snapshot.dates().computeIfAbsent(date, key -> new StoreScheduleException(id, key));
        row.update(request, actor);
        snapshot.calendar().validate();
        exceptions.save(row);
        return finish(store, snapshot, actor);
    }

    public StoreSchedule removeException(UUID id, long version, LocalDate date, UUID actor) {
        var store = current(id, version);
        var snapshot = editable(store, date);
        var row = snapshot.dates().remove(date);
        if (row == null) {
            throw new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.STORE_EXCEPTION_NOT_FOUND);
        }
        snapshot.calendar().validate();
        exceptions.delete(row);
        return finish(store, snapshot, actor);
    }

    private StoreSchedules.Snapshot editable(DarkStore store, LocalDate date) {
        var snapshot = schedules.load(store, true);
        if (date.isBefore(snapshot.now().toLocalDate()) || date.isAfter(StoreSchedules.LAST_DATE)) {
            throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.STORE_DATE_INVALID);
        }
        return snapshot;
    }

    private DarkStore current(UUID id, long version) {
        var store = locations.lock(id);
        StoreLocations.requireVersion(store.getVersion(), version);
        return store;
    }

    private StoreSchedule finish(DarkStore store, StoreSchedules.Snapshot snapshot, UUID actor) {
        store.scheduleChanged(actor);
        stores.flush();
        return snapshot.response(store);
    }
}
