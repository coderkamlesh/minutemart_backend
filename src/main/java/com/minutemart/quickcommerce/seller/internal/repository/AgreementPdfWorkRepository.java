package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.AgreementPdfWork;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgreementPdfWorkRepository extends JpaRepository<AgreementPdfWork, UUID> {
    Optional<AgreementPdfWork> findByAgreementIdAndStagingTrue(UUID agreementId);

    List<AgreementPdfWork> findByAgreementId(UUID agreementId);

    List<AgreementPdfWork> findByRetryAtLessThanEqualOrderByRetryAtAsc(Instant now, Pageable pageable);
}
