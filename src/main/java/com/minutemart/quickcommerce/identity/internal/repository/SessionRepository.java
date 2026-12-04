package com.minutemart.quickcommerce.identity.internal.repository;

import com.minutemart.quickcommerce.identity.internal.entity.Session;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface SessionRepository extends JpaRepository<Session, UUID> {

    // Requires an active transaction in the calling use case.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Session> findByRefreshTokenHash(String refreshTokenHash);
}
