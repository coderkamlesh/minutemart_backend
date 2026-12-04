package com.minutemart.quickcommerce.identity.internal.repository;

import com.minutemart.quickcommerce.identity.internal.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Query("select token.sessionId from RefreshToken token where token.tokenHash = :tokenHash")
    Optional<UUID> findSessionIdByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("delete from RefreshToken token where token.sessionId in "
            + "(select session.id from IdentitySession session where session.expiresAt < :cutoff)")
    int deleteAllForExpiredSessions(@Param("cutoff") Instant cutoff);
}
