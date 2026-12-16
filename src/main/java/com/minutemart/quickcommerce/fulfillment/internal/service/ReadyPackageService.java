package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import com.minutemart.quickcommerce.fulfillment.internal.entity.ShipmentPackage;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PackageCustody;
import com.minutemart.quickcommerce.fulfillment.internal.repository.ShipmentPackageRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReadyPackageService implements ReadyPackageApi {
    private final ShipmentPackageRepository packages;

    @Override
    public Optional<ReadyPackage> ready(UUID packageId) {
        return packages.findByIdAndCustody(packageId, PackageCustody.STORE).map(ShipmentPackage::ready);
    }

    @Override
    public List<ReadyPackage> readyAfter(UUID cursor) {
        var page = cursor == null
                ? packages.findTop100ByCustodyOrderByIdAsc(PackageCustody.STORE)
                : packages.findTop100ByCustodyAndIdGreaterThanOrderByIdAsc(PackageCustody.STORE, cursor);
        return page.stream().map(ShipmentPackage::ready).toList();
    }
}
