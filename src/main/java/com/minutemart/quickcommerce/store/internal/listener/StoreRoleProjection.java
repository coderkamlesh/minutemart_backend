package com.minutemart.quickcommerce.store.internal.listener;

import com.minutemart.quickcommerce.identity.api.StoreStaffAccountApi;
import com.minutemart.quickcommerce.store.events.StoreStaffChangedEvent;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.store.internal.repository.StoreStaffRepository;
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
class StoreRoleProjection {
    private final StoreStaffAccountApi accounts;
    private final StoreStaffRepository staff;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void onChange(StoreStaffChangedEvent event) {
        // Lock before reading assignments, even for revocation on blocked accounts.
        var accountId = event.accountId();
        accounts.lockAndCheckActive(accountId);
        var current = staff.designations(accountId, StaffStatus.ACTIVE);
        accounts.reconcileStoreRoles(accountId, current.contains(StaffDesignation.MANAGER),
                current.stream().anyMatch(role -> role != StaffDesignation.MANAGER));
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void recover() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof StoreStaffChangedEvent));
    }
}
