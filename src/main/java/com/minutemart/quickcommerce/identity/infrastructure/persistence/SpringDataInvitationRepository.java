package com.minutemart.quickcommerce.identity.infrastructure.persistence;

import com.minutemart.quickcommerce.identity.domain.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface SpringDataInvitationRepository extends JpaRepository<InvitationEntity, UUID> {

    Optional<InvitationEntity> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update InvitationEntity invitation "
            + "set invitation.status = :acceptedStatus, invitation.acceptedAt = :acceptedAt "
            + "where invitation.invitationId = :invitationId and invitation.status = :createdStatus")
    int markAccepted(
            @Param("invitationId") UUID invitationId,
            @Param("acceptedAt") Instant acceptedAt,
            @Param("acceptedStatus") InvitationStatus acceptedStatus,
            @Param("createdStatus") InvitationStatus createdStatus
    );
}
