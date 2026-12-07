package com.minutemart.quickcommerce.identity.internal.repository;

import com.minutemart.quickcommerce.identity.internal.entity.OtpChallenge;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, UUID> {

    // Requires an active transaction in the calling use case.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select challenge from OtpChallenge challenge where challenge.id = :id")
    Optional<OtpChallenge> findByIdForUpdate(@Param("id") UUID id);

    Optional<OtpChallenge> findTopByDestinationAndPurposeOrderByCreatedAtDesc(String destination, String purpose);

    long countByDestinationAndPurposeAndCreatedAtAfter(String destination, String purpose, Instant after);

    long countByRequestIpAndPurposeAndCreatedAtAfter(String requestIp, String purpose, Instant after);
}
