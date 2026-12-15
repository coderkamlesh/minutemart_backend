package com.minutemart.quickcommerce.serviceability.internal.service;

import com.minutemart.quickcommerce.customer.api.CustomerAddressApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityDecision;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import com.minutemart.quickcommerce.serviceability.internal.entity.StoreCoverage;
import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import com.minutemart.quickcommerce.serviceability.internal.exception.ServiceabilityException;
import com.minutemart.quickcommerce.serviceability.internal.repository.CoverageQueries.RankedStore;
import com.minutemart.quickcommerce.serviceability.internal.repository.CoverageQueries;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ServiceabilityQueryService implements ServiceabilityApi {
    private final CustomerAddressApi addresses;
    private final StoreOperationsApi stores;
    private final CoverageQueries coverageQueries;

    @Override
    public ServiceabilityDecision resolve(UUID customerId, UUID addressId) {
        Instant decisionTime = Instant.now();
        if (customerId == null || addressId == null) {
            return invalid(addressId, decisionTime);
        }
        var address = addresses.findAddress(customerId, addressId).orElse(null);
        if (address == null) {
            return invalid(addressId, decisionTime);
        }
        String countryCode;
        String postalCode;
        try {
            countryCode = StoreCoverage.normalizeCountryCode(address.countryCode());
            postalCode = StoreCoverage.normalizePostalCode(address.postalCode());
        } catch (ServiceabilityException malformed) {
            return invalid(addressId, decisionTime);
        }

        var ranked = coverageQueries.findRankedStores(countryCode, postalCode, CoverageStatus.ACTIVE);
        Long revision = ranked.isEmpty() ? null : ranked.getFirst().revision();
        if (ranked.isEmpty() || ranked.getFirst().storeId() == null) {
            return decision(ServiceabilityOutcome.UNCOVERED, addressId, countryCode, postalCode, null, revision,
                    decisionTime);
        }
        var candidates = ranked.stream().map(RankedStore::storeId).collect(Collectors.toUnmodifiableSet());
        var accepting = stores.acceptingStoreIds(candidates);
        var selected = ranked.stream().map(RankedStore::storeId).filter(accepting::contains).findFirst();
        var outcome = selected.isPresent() ? ServiceabilityOutcome.SERVICEABLE
                : ServiceabilityOutcome.TEMPORARILY_CLOSED;
        return decision(outcome, addressId, countryCode, postalCode, selected.orElse(null), revision, decisionTime);
    }

    private static ServiceabilityDecision invalid(UUID addressId, Instant decisionTime) {
        return decision(ServiceabilityOutcome.INVALID_ADDRESS, addressId, null, null, null, null, decisionTime);
    }

    private static ServiceabilityDecision decision(ServiceabilityOutcome outcome, UUID addressId, String countryCode,
            String postalCode, UUID storeId, Long coverageRevision, Instant decisionTime) {
        return ServiceabilityDecision.builder()
                .outcome(outcome)
                .addressId(addressId)
                .countryCode(countryCode)
                .postalCode(postalCode)
                .storeId(storeId)
                .coverageRevision(coverageRevision)
                .decisionTime(decisionTime)
                .build();
    }
}
