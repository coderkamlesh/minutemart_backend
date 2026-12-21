package com.minutemart.quickcommerce.serviceability.internal.repository;

import com.minutemart.quickcommerce.serviceability.internal.entity.CoverageScope;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CoverageScopeRepository extends JpaRepository<CoverageScope, UUID> {

    @Modifying
    @Query(value = """
            INSERT INTO serviceability.coverage_scope
                (id, country_code, postal_code, revision, created_at, updated_at)
            VALUES (:id, :countryCode, :postalCode, 0, :now, :now)
            ON CONFLICT (country_code, postal_code) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("countryCode") String countryCode,
            @Param("postalCode") String postalCode, @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CoverageScope s where s.countryCode = :countryCode and s.postalCode = :postalCode")
    Optional<CoverageScope> findForUpdate(@Param("countryCode") String countryCode,
            @Param("postalCode") String postalCode);

    Optional<CoverageScope> findByCountryCodeAndPostalCode(String countryCode, String postalCode);

    List<CoverageScope> findByCountryCodeAndPostalCodeIn(String countryCode, Collection<String> postalCodes);
}
