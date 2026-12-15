package com.minutemart.quickcommerce.serviceability.internal.service;

import com.minutemart.quickcommerce.serviceability.internal.dto.CoveragePage;
import com.minutemart.quickcommerce.serviceability.internal.dto.CoverageResponse;
import com.minutemart.quickcommerce.serviceability.internal.dto.CreateCoverageRequest;
import com.minutemart.quickcommerce.serviceability.internal.dto.UpdateCoverageRequest;
import com.minutemart.quickcommerce.serviceability.internal.entity.CoverageScope;
import com.minutemart.quickcommerce.serviceability.internal.entity.StoreCoverage;
import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import com.minutemart.quickcommerce.serviceability.internal.enums.ServiceabilityErrorCode;
import com.minutemart.quickcommerce.serviceability.internal.exception.ServiceabilityException;
import com.minutemart.quickcommerce.serviceability.internal.repository.CoverageScopeRepository;
import com.minutemart.quickcommerce.serviceability.internal.repository.StoreCoverageRepository;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CoverageService {
    private final CoverageScopeRepository scopes;
    private final StoreCoverageRepository coverages;
    private final StoreOperationsApi stores;

    public CoverageResponse create(CreateCoverageRequest request, UUID actor) {
        if (request == null) {
            throw invalid();
        }
        String countryCode = StoreCoverage.normalizeCountryCode(request.countryCode());
        String postalCode = StoreCoverage.normalizePostalCode(request.postalCode());
        int priority = StoreCoverage.requirePriority(request.priority());
        if (request.storeId() == null) {
            throw invalid();
        }
        if (!stores.exists(request.storeId())) {
            throw new ServiceabilityException(HttpStatus.NOT_FOUND,
                    ServiceabilityErrorCode.COVERAGE_STORE_NOT_FOUND);
        }

        Instant now = Instant.now();
        scopes.insertIfAbsent(UUID.randomUUID(), countryCode, postalCode, now);
        var scope = scopes.findForUpdate(countryCode, postalCode)
                .orElseThrow(() -> new IllegalStateException("Coverage scope missing after insert."));
        if (coverages.existsByCountryCodeAndPostalCodeAndStoreId(countryCode, postalCode, request.storeId())) {
            throw new ServiceabilityException(HttpStatus.CONFLICT, ServiceabilityErrorCode.COVERAGE_DUPLICATE);
        }
        var coverage = new StoreCoverage(scope.getId(), countryCode, postalCode, request.storeId(), priority, actor,
                now);
        var saved = coverages.saveAndFlush(coverage);
        scope.advance(now);
        scopes.flush();
        return CoverageResponse.from(saved, scope.getRevision());
    }

    public CoverageResponse updatePriority(UUID id, long version, UpdateCoverageRequest request, UUID actor) {
        if (request == null || request.priority() == null) {
            throw invalid();
        }
        var coverage = coverages.findByIdForUpdate(id).orElseThrow(CoverageService::notFound);
        coverage.requireVersion(version);
        var scope = lockScope(coverage);
        Instant now = Instant.now();
        if (!coverage.changePriority(request.priority(), actor, now)) {
            return CoverageResponse.from(coverage, scope.getRevision());
        }
        coverages.flush();
        scope.advance(now);
        scopes.flush();
        return CoverageResponse.from(coverage, scope.getRevision());
    }

    public CoverageResponse activate(UUID id, long version, UUID actor) {
        return changeStatus(id, version, actor, true);
    }

    public CoverageResponse deactivate(UUID id, long version, UUID actor) {
        return changeStatus(id, version, actor, false);
    }

    @Transactional(readOnly = true)
    public CoverageResponse get(UUID id) {
        var coverage = coverages.findById(id).orElseThrow(CoverageService::notFound);
        long revision = scopeRevision(coverage.getCountryCode(), coverage.getPostalCode());
        return CoverageResponse.from(coverage, revision);
    }

    @Transactional(readOnly = true)
    public CoveragePage list(String countryCode, String postalCode, UUID storeId, CoverageStatus status, int page,
            int size) {
        var result = coverages.list(countryCode, postalCode, storeId, status, CoveragePaging.request(page, size));
        Map<String, Long> revisions = revisions(result.getContent());
        return new CoveragePage(result.getContent().stream()
                .map(row -> CoverageResponse.from(row, revisions.getOrDefault(
                        locationKey(row.getCountryCode(), row.getPostalCode()), 0L)))
                .toList(), result.getNumber(), result.getSize(), result.getTotalElements());
    }

    private CoverageResponse changeStatus(UUID id, long version, UUID actor, boolean activate) {
        var coverage = coverages.findByIdForUpdate(id).orElseThrow(CoverageService::notFound);
        coverage.requireVersion(version);
        var scope = lockScope(coverage);
        Instant now = Instant.now();
        if (activate) {
            coverage.activate(actor, now);
        } else {
            coverage.deactivate(actor, now);
        }
        coverages.flush();
        scope.advance(now);
        scopes.flush();
        return CoverageResponse.from(coverage, scope.getRevision());
    }

    private CoverageScope lockScope(StoreCoverage coverage) {
        return scopes.findForUpdate(coverage.getCountryCode(), coverage.getPostalCode())
                .orElseThrow(() -> new IllegalStateException("Coverage scope missing."));
    }

    private long scopeRevision(String countryCode, String postalCode) {
        return scopes.findByCountryCodeAndPostalCode(countryCode, postalCode)
                .map(CoverageScope::getRevision)
                .orElse(0L);
    }

    private Map<String, Long> revisions(List<StoreCoverage> rows) {
        Map<String, Set<String>> postalsByCountry = rows.stream().collect(Collectors.groupingBy(
                StoreCoverage::getCountryCode,
                Collectors.mapping(StoreCoverage::getPostalCode, Collectors.toSet())));
        Map<String, Long> revisions = new HashMap<>();
        postalsByCountry.forEach((countryCode, postalCodes) -> scopes
                .findByCountryCodeAndPostalCodeIn(countryCode, postalCodes)
                .forEach(scope -> revisions.put(locationKey(scope.getCountryCode(), scope.getPostalCode()),
                        scope.getRevision())));
        return revisions;
    }

    private static String locationKey(String countryCode, String postalCode) {
        return countryCode + "|" + postalCode;
    }

    private static ServiceabilityException notFound() {
        return new ServiceabilityException(HttpStatus.NOT_FOUND, ServiceabilityErrorCode.COVERAGE_NOT_FOUND);
    }

    private static ServiceabilityException invalid() {
        return new ServiceabilityException(HttpStatus.BAD_REQUEST, ServiceabilityErrorCode.COVERAGE_INVALID);
    }
}
