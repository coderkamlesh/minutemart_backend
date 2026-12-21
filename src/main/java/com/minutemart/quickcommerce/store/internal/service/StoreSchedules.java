package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.OperatingWindow;
import com.minutemart.quickcommerce.store.internal.dto.StoreSchedule;
import com.minutemart.quickcommerce.store.internal.dto.WeeklyHours;
import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.entity.StoreOperatingHour;
import com.minutemart.quickcommerce.store.internal.entity.StoreScheduleException;
import com.minutemart.quickcommerce.store.internal.repository.StoreOperatingHourRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreScheduleExceptionRepository;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreSchedules {
    static final LocalDate LAST_DATE = LocalDate.of(9999, 12, 31);
    private final StoreOperatingHourRepository hours;
    private final StoreScheduleExceptionRepository exceptions;

    Map<UUID, Snapshot> loadCurrent(List<DarkStore> stores) {
        var snapshots = new HashMap<UUID, Snapshot>();
        if (stores.isEmpty()) {
            return snapshots;
        }
        Instant instant = Instant.now();
        LocalDate first = LocalDate.MAX;
        LocalDate last = LocalDate.MIN;
        for (var store : stores) {
            var local = LocalDateTime.ofInstant(instant, ZoneId.of(store.getTimezone()));
            var today = local.toLocalDate();
            if (today.isBefore(first)) {
                first = today;
            }
            if (today.isAfter(last)) {
                last = today;
            }
            snapshots.put(store.getId(), new Snapshot(local, new EnumMap<>(DayOfWeek.class), new TreeMap<>()));
        }
        hours.findAllByStoreIdIn(snapshots.keySet()).forEach(row ->
                snapshots.get(row.getStoreId()).week().put(row.getDayOfWeek(), row));
        exceptions.findAllByStoreIdInAndExceptionDateBetween(snapshots.keySet(), first.minusDays(1), last)
                .forEach(row -> snapshots.get(row.getStoreId()).dates().put(row.getExceptionDate(), row));
        return snapshots;
    }

    Snapshot load(DarkStore store, boolean includeFuture) {
        var now = LocalDateTime.now(ZoneId.of(store.getTimezone()));
        var today = now.toLocalDate();
        var week = new EnumMap<DayOfWeek, StoreOperatingHour>(DayOfWeek.class);
        hours.findAllByStoreId(store.getId()).forEach(row -> week.put(row.getDayOfWeek(), row));
        var dates = new TreeMap<LocalDate, StoreScheduleException>();
        exceptions.range(store.getId(), today.minusDays(1), includeFuture ? LAST_DATE : today)
                .forEach(row -> dates.put(row.getExceptionDate(), row));
        return new Snapshot(now, week, dates);
    }

    record Snapshot(LocalDateTime now, EnumMap<DayOfWeek, StoreOperatingHour> week,
            TreeMap<LocalDate, StoreScheduleException> dates) {
        StoreCalendar calendar() {
            var regular = new EnumMap<DayOfWeek, OperatingWindow>(DayOfWeek.class);
            week.forEach((day, row) -> regular.put(day, row.window()));
            var overrides = new TreeMap<LocalDate, OperatingWindow>();
            dates.forEach((date, row) -> overrides.put(date, row.window()));
            return new StoreCalendar(regular, overrides);
        }

        StoreSchedule response(DarkStore store) {
            var days = week.values().stream()
                    .map(row -> new WeeklyHours.Day(row.getDayOfWeek(), row.window())).toList();
            var overrides = dates.values().stream().map(row -> new StoreSchedule.ExceptionDay(
                    row.getExceptionDate(), row.window(), row.getReason())).toList();
            return new StoreSchedule(store.getVersion(), store.getTimezone(), days, overrides);
        }
    }
}
