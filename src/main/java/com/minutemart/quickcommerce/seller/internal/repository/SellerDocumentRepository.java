package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerDocumentRepository extends JpaRepository<SellerDocument, UUID> {
    List<SellerDocument> findBySellerIdAndStateOrderByDocumentType(UUID sellerId, DocumentState state);

    Optional<SellerDocument> findBySellerIdAndIdAndState(UUID sellerId, UUID id, DocumentState state);

    Optional<SellerDocument> findBySellerIdAndDocumentTypeAndState(
            UUID sellerId, SellerDocumentType type, DocumentState state);

    Optional<SellerDocument> findBySellerIdAndDocumentTypeAndIdempotencyKey(
            UUID sellerId, SellerDocumentType type, String key);

    List<SellerDocument> findByRetryAtLessThanEqualOrderByRetryAtAsc(Instant now, Pageable pageable);

    List<SellerDocument> findBySellerIdInAndStateIn(Set<UUID> ids, Set<DocumentState> states);
}
