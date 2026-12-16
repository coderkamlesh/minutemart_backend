package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.enums.AssignmentErrorCode;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.AssignmentException;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import com.minutemart.quickcommerce.identity.api.DeliveryPartnerAccountApi;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AssignmentEligibility {
    private final DeliveryPartnerRepository partners;
    private final DeliveryPartnerAccountApi accounts;
    private final ReadyPackageApi packages;

    void requireEligible(UUID storeId, UUID packageId, UUID orderId, UUID partnerId) {
        // Read only the immutable account ID before locking. Suspension uses the same account lock.
        var accountId = partners.accountForStore(partnerId, storeId).orElseThrow(this::ineligible);
        if (!accounts.lockAndCheckActive(accountId)
                || !partners.existsByIdAndStatus(partnerId, PartnerStatus.ACTIVE)) {
            throw ineligible();
        }
        packages.ready(packageId)
                .filter(item -> item.storeId().equals(storeId) && item.orderId().equals(orderId))
                .orElseThrow(() -> new AssignmentException(HttpStatus.CONFLICT,
                        AssignmentErrorCode.ASSIGNMENT_PACKAGE_UNAVAILABLE));
    }

    private AssignmentException ineligible() {
        return new AssignmentException(HttpStatus.CONFLICT, AssignmentErrorCode.ASSIGNMENT_PARTNER_INELIGIBLE);
    }
}
