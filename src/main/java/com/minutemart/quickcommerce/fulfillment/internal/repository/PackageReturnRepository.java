package com.minutemart.quickcommerce.fulfillment.internal.repository;

import com.minutemart.quickcommerce.fulfillment.internal.entity.PackageReturn;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PackageReturnRepository extends JpaRepository<PackageReturn, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PackageReturn r where r.packageId = :id")
    Optional<PackageReturn> lockByPackageId(@Param("id") UUID id);
}
