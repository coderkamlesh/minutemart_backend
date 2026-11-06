package com.minutemart.quickcommerce.identity.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface SpringDataIdentityAccountRepository extends JpaRepository<IdentityAccountEntity, UUID> {

    Optional<IdentityAccountEntity> findByPhoneNumber(String phoneNumber);

    @Modifying
    @Query("update IdentityAccountEntity account "
            + "set account.failedLoginAttempts = account.failedLoginAttempts + 1, "
            + "account.lockedUntil = case when account.failedLoginAttempts + 1 >= :maxAttempts "
            + "then :lockedUntil else account.lockedUntil end "
            + "where account.identityId = :identityId")
    int recordFailedLogin(
            @Param("identityId") UUID identityId,
            @Param("maxAttempts") int maxAttempts,
            @Param("lockedUntil") Instant lockedUntil
    );
}
