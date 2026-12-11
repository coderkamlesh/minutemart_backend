package com.minutemart.quickcommerce.customer.internal.repository;

import com.minutemart.quickcommerce.customer.internal.entity.ProfileImageAttachment;
import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;

public interface ProfileImageAttachmentRepository extends JpaRepository<ProfileImageAttachment, UUID> {
    Optional<ProfileImageAttachment> findByAccountIdAndIdempotencyKey(UUID accountId, String key);
    List<ProfileImageAttachment> findByAccountIdAndState(UUID accountId, ProfileImageState state);
    List<ProfileImageAttachment> findByStateInAndRetryAtLessThanEqualOrderByRetryAtAsc(
            List<ProfileImageState> states, Instant now, Pageable pageable);

    @Query("""
            select a.storageObjectId from ProfileImageAttachment a, Customer c
            where c.accountId = :accountId and c.profileImageAttachmentId = a.id and a.id = :mediaId
              and a.accountId = c.accountId and a.state = :state and c.status = :status
            """)
    Optional<UUID> findVisibleObject(@Param("accountId") UUID accountId, @Param("mediaId") UUID mediaId,
            @Param("state") ProfileImageState state, @Param("status") CustomerStatus status);
}
