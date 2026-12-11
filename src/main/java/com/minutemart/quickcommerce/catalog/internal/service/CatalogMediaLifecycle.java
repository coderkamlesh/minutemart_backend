package com.minutemart.quickcommerce.catalog.internal.service;

import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.repository.MediaAttachmentRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Called only inside the owner mutation's transaction and row lock. */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class CatalogMediaLifecycle {
    private final MediaAttachmentRepository attachments;

    public void retire(UUID attachmentId) {
        if (attachmentId != null) {
            attachments.findById(attachmentId).ifPresent(a -> a.retire(Instant.now()));
        }
    }

    public void cancelStaged(MediaOwnerType type, UUID ownerId) {
        attachments.findByOwnerTypeAndOwnerIdAndState(type, ownerId, MediaAttachmentState.STAGED)
                .forEach(a -> a.retire(Instant.now()));
    }
}
