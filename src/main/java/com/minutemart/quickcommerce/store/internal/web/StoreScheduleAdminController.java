package com.minutemart.quickcommerce.store.internal.web;

import com.minutemart.quickcommerce.store.internal.dto.ScheduleOverride;
import com.minutemart.quickcommerce.store.internal.dto.StoreSchedule;
import com.minutemart.quickcommerce.store.internal.dto.WeeklyHours;
import com.minutemart.quickcommerce.store.internal.service.StoreScheduleService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/stores/{storeId}/operating-hours")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreScheduleAdminController {
    private final StoreScheduleService schedules;

    @GetMapping
    ResponseEntity<ApiResponse<StoreSchedule>> get(@PathVariable UUID storeId) {
        return ok(schedules.get(storeId), "Store schedule retrieved.");
    }

    @PutMapping
    ResponseEntity<ApiResponse<StoreSchedule>> replace(@PathVariable UUID storeId, @RequestParam long version,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody WeeklyHours request) {
        return ok(schedules.replaceWeek(storeId, version, request, AuthenticatedAccount.accountId(jwt)),
                "Weekly hours updated.");
    }

    @PutMapping("/exceptions/{date}")
    ResponseEntity<ApiResponse<StoreSchedule>> setException(@PathVariable UUID storeId, @PathVariable LocalDate date,
            @RequestParam long version, @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ScheduleOverride request) {
        return ok(schedules.setException(storeId, version, date, request, AuthenticatedAccount.accountId(jwt)),
                "Schedule exception saved.");
    }

    @DeleteMapping("/exceptions/{date}")
    ResponseEntity<ApiResponse<StoreSchedule>> removeException(@PathVariable UUID storeId, @PathVariable LocalDate date,
            @RequestParam long version, @AuthenticationPrincipal Jwt jwt) {
        return ok(schedules.removeException(storeId, version, date, AuthenticatedAccount.accountId(jwt)),
                "Schedule exception removed.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
