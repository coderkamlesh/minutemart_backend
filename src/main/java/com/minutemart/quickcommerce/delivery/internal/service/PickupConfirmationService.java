package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.dto.PickupRequest;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.enums.PickupErrorCode;
import com.minutemart.quickcommerce.delivery.internal.exception.PickupException;
import com.minutemart.quickcommerce.delivery.internal.repository.AssignmentRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Handoff;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Receipt;
import com.minutemart.quickcommerce.identity.api.DeliveryPartnerAccountApi;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PickupConfirmationService {
    private final StoreStockApi stores;
    private final AssignmentRepository assignments;
    private final DeliveryPartnerRepository partners;
    private final DeliveryPartnerAccountApi accounts;
    private final PickupProofs proofs;
    private final PackagePickupApi custody;

    @Transactional
    public Receipt confirm(UUID store, UUID packageId, UUID keeper, Set<String> roles, PickupRequest request) {
        stores.requireKeeper(store, keeper, roles);
        assignments.lockIntake(store, packageId).orElseThrow(this::missing);
        var current = assignments.current(store, packageId)
                .filter(row -> row.assignmentId().equals(request.assignmentId()))
                .orElseThrow(this::missing);
        UUID partner = current.partnerId();
        UUID account = partners.accountForStore(partner, store).orElseThrow(this::missing);
        if (account.equals(keeper)) {
            throw denied();
        }
        Instant expiry = proofs.matchingExpiry(current.assignmentId(), request.proof());
        var handoff = Handoff.builder().storeId(store).packageId(packageId)
                .assignmentId(current.assignmentId()).transferId(request.transferId())
                .keeperId(keeper).partnerId(partner).packageCode(request.packageCode().strip())
                .expiresAt(expiry).build();
        var completed = custody.replay(handoff);
        if (completed.isPresent()) {
            return completed.get();
        }
        if (!accounts.lockAndCheckActive(account) || !partners.existsByIdAndStatus(partner, PartnerStatus.ACTIVE)) {
            throw denied();
        }
        if (!Instant.now().isBefore(expiry)) {
            throw new PickupException(HttpStatus.FORBIDDEN, PickupErrorCode.PICKUP_PROOF_INVALID);
        }
        return custody.transfer(handoff);
    }

    private PickupException denied() {
        return new PickupException(HttpStatus.FORBIDDEN, PickupErrorCode.PICKUP_DENIED);
    }

    private PickupException missing() {
        return new PickupException(HttpStatus.NOT_FOUND, PickupErrorCode.PICKUP_ASSIGNMENT_NOT_FOUND);
    }
}
