package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.repository.PackageIntakeRepository;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PackageIntake {
    private final ReadyPackageApi packages;
    private final PackageIntakeRepository repository;

    public void receive(UUID packageId) {
        packages.ready(packageId).ifPresent(repository::insertOnce);
    }
}
