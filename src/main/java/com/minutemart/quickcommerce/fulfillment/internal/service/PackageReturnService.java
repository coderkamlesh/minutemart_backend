package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.api.PackageReturnApi;
import com.minutemart.quickcommerce.fulfillment.internal.entity.PackageReturn;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PackageReturnRepository;
import com.minutemart.quickcommerce.fulfillment.internal.repository.ShipmentPackageRepository;
import java.time.Instant;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PackageReturnService implements PackageReturnApi {
    private final ShipmentPackageRepository packages;
    private final PackageReturnRepository returns;

    @Override
    @Transactional(readOnly = true)
    public Optional<Receipt> replay(Handoff command) {
        return returns.findById(command.packageId()).map(row -> row.replay(command));
    }

    @Override
    @Transactional
    public Receipt receive(Handoff command) {
        var shipment = packages.lockForPickup(command.packageId(), command.storeId())
                .orElseThrow(() -> new PickException(PickError.PACKAGE_NOT_FOUND));
        var existing = returns.findById(command.packageId());
        if (existing.isPresent()) {
            return existing.get().replay(command);
        }
        if (!Instant.now().isBefore(command.expiresAt())) {
            throw new PickException(PickError.PACKAGE_HANDOFF_CONFLICT);
        }
        return returns.saveAndFlush(new PackageReturn(shipment, command, Instant.now())).receipt();
    }
}
