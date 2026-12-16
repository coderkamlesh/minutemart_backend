package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.dto.PickupAssignment;
import com.minutemart.quickcommerce.delivery.internal.dto.PickupProof;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.enums.PickupErrorCode;
import com.minutemart.quickcommerce.delivery.internal.exception.PickupException;
import com.minutemart.quickcommerce.delivery.internal.repository.AssignmentRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.PickupRepository;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import com.minutemart.quickcommerce.identity.api.DeliveryPartnerAccountApi;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class PartnerPickupService {
    private final PickupRepository pickups;
    private final AssignmentRepository assignments;
    private final DeliveryPartnerRepository partners;
    private final DeliveryPartnerAccountApi accounts;
    private final ReadyPackageApi packages;
    private final PickupProofs proofs;

    public List<PickupAssignment> list(UUID account, Set<String> roles) {
        requireRole(roles);
        if (!accounts.lockAndCheckActive(account)
                || !partners.existsByAccountIdAndStatus(account, PartnerStatus.ACTIVE)) {
            throw denied();
        }
        return pickups.list(account).stream()
                .filter(item -> packages.ready(item.packageId())
                        .filter(row -> row.storeId().equals(item.storeId())).isPresent())
                .toList();
    }

    public PickupProof issue(UUID account, Set<String> roles, UUID assignmentId) {
        requireRole(roles);
        var item = pickups.assigned(account, assignmentId).orElseThrow(this::missing);
        var order = assignments.lockIntake(item.storeId(), item.packageId()).orElseThrow(this::missing);
        if (!accounts.lockAndCheckActive(account)) {
            throw denied();
        }
        // A reassignment or suspension may have committed while waiting for either lock.
        pickups.assigned(account, assignmentId).orElseThrow(this::missing);
        packages.ready(item.packageId())
                .filter(row -> row.storeId().equals(item.storeId()) && row.orderId().equals(order))
                .orElseThrow(() -> new PickupException(HttpStatus.CONFLICT, PickupErrorCode.PICKUP_UNAVAILABLE));
        return proofs.issue(assignmentId);
    }

    private void requireRole(Set<String> roles) {
        if (!roles.contains("DELIVERY_PARTNER")) {
            throw denied();
        }
    }

    private PickupException denied() {
        return new PickupException(HttpStatus.FORBIDDEN, PickupErrorCode.PICKUP_DENIED);
    }

    private PickupException missing() {
        return new PickupException(HttpStatus.NOT_FOUND, PickupErrorCode.PICKUP_ASSIGNMENT_NOT_FOUND);
    }
}
