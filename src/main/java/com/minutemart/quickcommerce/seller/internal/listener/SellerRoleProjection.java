package com.minutemart.quickcommerce.seller.internal.listener;

import com.minutemart.quickcommerce.identity.api.SellerRoleApi;
import com.minutemart.quickcommerce.seller.events.SellerApprovedEvent;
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
class SellerRoleProjection {
    private final SellerRoleApi roles;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void onApproval(SellerApprovedEvent event) {
        roles.grantSellerRole(event.ownerAccountId());
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void recover() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof SellerApprovedEvent));
    }
}
