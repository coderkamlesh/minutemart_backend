package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import com.minutemart.quickcommerce.customer.internal.repository.ProfileImageAttachmentRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class CustomerProfileImageLifecycle {
    private final ProfileImageAttachmentRepository attachments;

    public void retire(UUID attachmentId) {
        if (attachmentId != null) {
            attachments.findById(attachmentId).ifPresent(a -> a.retire(Instant.now()));
        }
    }
    public void cancelStaged(UUID accountId) {
        attachments.findByAccountIdAndState(accountId, ProfileImageState.STAGED)
                .forEach(a -> a.retire(Instant.now()));
    }
}
