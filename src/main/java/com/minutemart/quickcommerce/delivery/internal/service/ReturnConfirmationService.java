package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.dto.ReturnRequest;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.enums.ReturnErrorCode;
import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.ReturnException;
import com.minutemart.quickcommerce.delivery.internal.repository.AssignmentRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryTripRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.TripOperations;
import com.minutemart.quickcommerce.fulfillment.api.PackageReturnApi;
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
public class ReturnConfirmationService {
    private final StoreStockApi stores;
    private final AssignmentRepository assignments;
    private final DeliveryPartnerRepository partners;
    private final DeliveryPartnerAccountApi accounts;
    private final ReturnProofs proofs;
    private final PackageReturnApi returns;
    private final DeliveryTripRepository trips;
    private final TripOperations operations;

    @Transactional
    public PackageReturnApi.Receipt confirm(UUID store, UUID packageId, UUID keeper, Set<String> roles,
                                            ReturnRequest request) {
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
        var trip = trips.findById(packageId).orElseThrow(this::missing);
        var handoff = PackageReturnApi.Handoff.builder().storeId(store).packageId(packageId)
                .operationId(request.operationId()).assignmentId(current.assignmentId())
                .partnerId(partner).keeperId(keeper).expiresAt(expiry).build();
        if (trip.progress().status() == TripStatus.RETURNED) {
            operations.recordReturn(packageId, current.assignmentId(), request.operationId(), keeper,
                    trip.progress().attemptNumber(), Instant.now());
            return returns.receive(handoff);
        }
        if (trip.progress().status() != TripStatus.RETURN_PENDING) {
            throw conflict();
        }
        if (!accounts.lockAndCheckActive(account)
                || !partners.existsByIdAndStatus(partner, PartnerStatus.ACTIVE)) {
            throw denied();
        }
        if (!Instant.now().isBefore(expiry)) {
            throw new ReturnException(HttpStatus.FORBIDDEN, ReturnErrorCode.RETURN_PROOF_INVALID);
        }
        var receipt = returns.receive(handoff);
        trip.returned();
        operations.recordReturn(packageId, current.assignmentId(), request.operationId(), keeper,
                trip.progress().attemptNumber(), Instant.now());
        return receipt;
    }

    private ReturnException denied() {
        return new ReturnException(HttpStatus.FORBIDDEN, ReturnErrorCode.RETURN_DENIED);
    }

    private ReturnException missing() {
        return new ReturnException(HttpStatus.NOT_FOUND, ReturnErrorCode.RETURN_NOT_FOUND);
    }

    private ReturnException conflict() {
        return new ReturnException(HttpStatus.CONFLICT, ReturnErrorCode.RETURN_STATE_CONFLICT);
    }
}
