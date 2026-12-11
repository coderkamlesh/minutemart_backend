package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;

public interface MediaAttachmentRepository extends JpaRepository<MediaAttachment, UUID> {
    Optional<MediaAttachment> findByOwnerTypeAndOwnerIdAndIdempotencyKey(MediaOwnerType type, UUID ownerId, String key);
    List<MediaAttachment> findByOwnerTypeAndOwnerIdAndState(MediaOwnerType type, UUID ownerId, MediaAttachmentState state);
    List<MediaAttachment> findByStateInAndRetryAtLessThanEqualOrderByRetryAtAsc(
            List<MediaAttachmentState> states, Instant now, Pageable pageable);

    @Query("""
            select a.storageObjectId from MediaAttachment a, Category c
            where c.id = :ownerId and c.mediaAttachmentId = a.id and a.id = :mediaId
              and a.ownerId = c.id and a.ownerType = :type and a.state = :state and c.status = :status
            """)
    Optional<UUID> findVisibleCategoryObject(@Param("ownerId") UUID ownerId, @Param("mediaId") UUID mediaId,
            @Param("type") MediaOwnerType type, @Param("state") MediaAttachmentState state,
            @Param("status") CatalogStatus status);

    @Query("""
            select a.storageObjectId from MediaAttachment a, Brand b
            where b.id = :ownerId and b.mediaAttachmentId = a.id and a.id = :mediaId
              and a.ownerId = b.id and a.ownerType = :type and a.state = :state and b.status = :status
            """)
    Optional<UUID> findVisibleBrandObject(@Param("ownerId") UUID ownerId, @Param("mediaId") UUID mediaId,
            @Param("type") MediaOwnerType type, @Param("state") MediaAttachmentState state,
            @Param("status") CatalogStatus status);

    @Query("""
            select a.storageObjectId from MediaAttachment a, SkuImage i, ProductSku s, Product p
            where s.id = :ownerId and i.id = :imageId and i.skuId = s.id
              and i.mediaAttachmentId = a.id and a.ownerId = s.id and a.ownerType = :type
              and a.state = :state and s.status = :skuStatus
              and p.id = s.productId and p.status = :productStatus
            """)
    Optional<UUID> findVisibleSkuObject(@Param("ownerId") UUID ownerId, @Param("imageId") UUID imageId,
            @Param("type") MediaOwnerType type, @Param("state") MediaAttachmentState state,
            @Param("skuStatus") SkuStatus skuStatus, @Param("productStatus") ProductStatus productStatus);
}
