package com.minutemart.quickcommerce.serviceability.internal.repository;

import com.minutemart.quickcommerce.serviceability.internal.entity.StoreCoverage;
import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreCoverageRepository extends JpaRepository<StoreCoverage, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from StoreCoverage c where c.id = :id")
    Optional<StoreCoverage> findByIdForUpdate(@Param("id") UUID id);

    boolean existsByCountryCodeAndPostalCodeAndStoreId(String countryCode, String postalCode, UUID storeId);

    @Query("""
            select c from StoreCoverage c
            where (:countryCode is null or c.countryCode = :countryCode)
              and (:postalCode is null or c.postalCode = :postalCode)
              and (:storeId is null or c.storeId = :storeId)
              and (:status is null or c.status = :status)
            order by c.countryCode, c.postalCode, c.priority, c.storeId
            """)
    Page<StoreCoverage> list(@Param("countryCode") String countryCode, @Param("postalCode") String postalCode,
            @Param("storeId") UUID storeId, @Param("status") CoverageStatus status, Pageable pageable);
}
