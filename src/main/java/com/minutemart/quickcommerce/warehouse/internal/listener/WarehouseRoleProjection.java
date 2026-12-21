package com.minutemart.quickcommerce.warehouse.internal.listener;

import com.minutemart.quickcommerce.identity.api.WarehouseStaffAccountApi;
import com.minutemart.quickcommerce.warehouse.events.WarehouseStaffChangedEvent;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseStaffRepository;
import java.time.Duration;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseRoleProjection {
    private final WarehouseStaffAccountApi accounts;
    private final WarehouseStaffRepository staff;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void onChange(WarehouseStaffChangedEvent event) {
        // Lock before reading assignments, even for revocation on blocked accounts.
        var accountId = event.accountId();
        accounts.lockAndCheckActive(accountId);
        var current = staff.designations(accountId, StaffStatus.ACTIVE);
        accounts.reconcileWarehouseRoles(accountId, current.contains(StaffDesignation.MANAGER),
                current.stream().anyMatch(role -> role != StaffDesignation.MANAGER));
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void recover() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof WarehouseStaffChangedEvent));
    }
}
