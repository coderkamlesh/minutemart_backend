package com.minutemart.quickcommerce.storage.internal.repository;

import com.minutemart.quickcommerce.storage.internal.entity.RetiredObjectAttempt;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RetiredObjectAttemptRepository extends JpaRepository<RetiredObjectAttempt, UUID> {

    List<RetiredObjectAttempt> findByNextCheckAtLessThanEqualOrderByNextCheckAtAsc(Instant now, Pageable pageable);

    Optional<RetiredObjectAttempt> findByObjectKey(String objectKey);
}
