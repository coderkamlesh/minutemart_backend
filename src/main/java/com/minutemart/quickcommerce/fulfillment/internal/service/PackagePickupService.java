package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi;
import com.minutemart.quickcommerce.fulfillment.internal.entity.ShipmentPackage;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.fulfillment.internal.repository.ShipmentPackageRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PackagePickupService implements PackagePickupApi {
    private final ShipmentPackageRepository packages;

    @Override
    @Transactional(readOnly = true)
    public Optional<Receipt> completed(UUID storeId, UUID packageId) {
        return packages.findByIdAndStoreId(packageId, storeId).flatMap(ShipmentPackage::completedPickup);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Receipt> replay(Handoff command) {
        return packages.findByIdAndStoreId(command.packageId(), command.storeId())
                .orElseThrow(() -> new PickException(PickError.PACKAGE_NOT_FOUND))
                .pickupReplay(command);
    }

    @Override
    @Transactional
    public Receipt transfer(Handoff command) {
        var shipment = packages.lockForPickup(command.packageId(), command.storeId())
                .orElseThrow(() -> new PickException(PickError.PACKAGE_NOT_FOUND));
        var receipt = shipment.handOver(command, Instant.now());
        try {
            packages.flush();
        } catch (DataIntegrityViolationException conflict) {
            throw new PickException(PickError.PACKAGE_HANDOFF_CONFLICT);
        }
        return receipt;
    }
}
