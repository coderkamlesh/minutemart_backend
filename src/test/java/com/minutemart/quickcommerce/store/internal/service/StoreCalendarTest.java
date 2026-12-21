package com.minutemart.quickcommerce.store.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.store.internal.dto.OperatingWindow;
import com.minutemart.quickcommerce.store.internal.enums.WindowMode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StoreCalendarTest {
    private static final LocalDate SUNDAY = LocalDate.of(2027, 1, 3);
    private static final OperatingWindow CLOSED = new OperatingWindow(WindowMode.CLOSED, null, null);
    private static final OperatingWindow ALL_DAY = new OperatingWindow(WindowMode.ALL_DAY, null, null);
    private static final OperatingWindow NIGHT =
            new OperatingWindow(WindowMode.OVERNIGHT, LocalTime.of(22, 0), LocalTime.of(6, 0));

    private static EnumMap<DayOfWeek, OperatingWindow> closedWeek() {
        var week = new EnumMap<DayOfWeek, OperatingWindow>(DayOfWeek.class);
        for (var day : DayOfWeek.values()) {
            week.put(day, CLOSED);
        }
        return week;
    }

    @Test
    void overnightCrossesWeekBoundaryWithExclusiveClosingTime() {
        var week = closedWeek();
        week.put(DayOfWeek.SUNDAY, NIGHT);
        var schedule = new StoreCalendar(week, Map.of());
        schedule.validate();
        assertThat(schedule.openAt(SUNDAY.atTime(21, 59))).isFalse();
        assertThat(schedule.openAt(SUNDAY.atTime(22, 0))).isTrue();
        assertThat(schedule.openAt(SUNDAY.plusDays(1).atStartOfDay())).isTrue();
        assertThat(schedule.openAt(SUNDAY.plusDays(1).atTime(6, 0))).isFalse();
    }

    @Test
    void holidayOverridesCarryoverAndRegularOpeningFromMidnight() {
        var week = closedWeek();
        week.put(DayOfWeek.SUNDAY, NIGHT);
        week.put(DayOfWeek.MONDAY, new OperatingWindow(WindowMode.OPEN, LocalTime.NOON, LocalTime.of(18, 0)));
        var monday = SUNDAY.plusDays(1);
        var schedule = new StoreCalendar(week, Map.of(monday, CLOSED));
        assertThat(schedule.openAt(monday.atStartOfDay())).isFalse();
        assertThat(schedule.openAt(monday.atTime(13, 0))).isFalse();
        assertThat(schedule.openAt(monday.plusWeeks(1).atTime(13, 0))).isTrue();
    }

    @Test
    void overnightExceptionCarriesIntoOrdinaryDayButCannotOverlapNextOpening() {
        var week = closedWeek();
        var exceptions = Map.of(SUNDAY, NIGHT);
        var schedule = new StoreCalendar(week, exceptions);
        assertThat(schedule.openAt(SUNDAY.plusDays(1).atTime(5, 59))).isTrue();
        week.put(DayOfWeek.MONDAY, ALL_DAY);
        assertThatThrownBy(schedule::validate).isInstanceOf(DarkStoreException.class);
        var overridden = new StoreCalendar(week, Map.of(SUNDAY, NIGHT, SUNDAY.plusDays(1), ALL_DAY));
        overridden.validate();
        assertThat(overridden.openAt(SUNDAY.plusDays(1).atTime(23, 59))).isTrue();
    }

    @Test
    void touchingWeeklyWindowsAreValidButOverlapsAreRejected() {
        var week = closedWeek();
        week.put(DayOfWeek.SUNDAY, NIGHT);
        week.put(DayOfWeek.MONDAY, new OperatingWindow(WindowMode.OPEN, LocalTime.of(6, 0), LocalTime.NOON));
        var schedule = new StoreCalendar(week, Map.of());
        schedule.validate();
        week.put(DayOfWeek.MONDAY, new OperatingWindow(WindowMode.OPEN, LocalTime.of(5, 59), LocalTime.NOON));
        assertThatThrownBy(schedule::validate).isInstanceOf(DarkStoreException.class);
    }

    @Test
    void incompleteWeekFailsClosedAndEqualTimesDoNotMeanAllDay() {
        var schedule = new StoreCalendar(Map.of(), Map.of(SUNDAY, ALL_DAY));
        assertThat(schedule.openAt(SUNDAY.atStartOfDay())).isFalse();
        assertThatThrownBy(schedule::requireWeek).isInstanceOf(DarkStoreException.class);
        var ambiguous = new OperatingWindow(WindowMode.OPEN, LocalTime.NOON, LocalTime.NOON);
        assertThatThrownBy(ambiguous::validate).isInstanceOf(DarkStoreException.class);
    }
}
