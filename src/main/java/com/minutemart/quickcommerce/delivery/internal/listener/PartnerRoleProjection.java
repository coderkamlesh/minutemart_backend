package com.minutemart.quickcommerce.delivery.internal.listener;

import com.minutemart.quickcommerce.identity.api.DeliveryPartnerAccountApi;
import com.minutemart.quickcommerce.delivery.events.DeliveryPartnerChanged;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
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
class PartnerRoleProjection {
    private final DeliveryPartnerAccountApi accounts;
    private final DeliveryPartnerRepository partners;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void onChange(DeliveryPartnerChanged event) {
        // Lock before reading assignments, even for revocation on blocked accounts.
        var accountId = event.accountId();
        accounts.lockAndCheckActive(accountId);
        boolean approved = partners.existsByAccountIdAndStatus(accountId, PartnerStatus.ACTIVE);
        accounts.reconcilePartnerRole(accountId, approved);
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void recover() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof DeliveryPartnerChanged));
    }
}
