package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerProfileResponse;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.ProfileImageAttachment;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import com.minutemart.quickcommerce.customer.internal.repository.ProfileImageAttachmentRepository;
import com.minutemart.quickcommerce.shared.media.MediaException;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CustomerProfileImageTransactions {
    private final CustomerRepository customers;
    private final ProfileImageAttachmentRepository attachments;
    private final CustomerProfileImageLifecycle lifecycle;
    private final EntityManager entityManager;

    public void authorize(UUID accountId) { ensureActive(lockCustomer(accountId)); }

    public ProfileImageAttachment stage(UUID accountId, UUID storageId, String key, String fingerprint) {
        ensureActive(lockCustomer(accountId));
        var existing = attachments.findByAccountIdAndIdempotencyKey(accountId, key);
        if (existing.isPresent()) {
            entityManager.refresh(existing.get());
            existing.get().verifyReplay(fingerprint);
            if (!existing.get().getStorageObjectId().equals(storageId)) { throw MediaException.conflict(); }
            return existing.get();
        }
        if (!attachments.findByAccountIdAndState(accountId, ProfileImageState.STAGED).isEmpty()) {
            throw MediaException.conflict();
        }
        return attachments.saveAndFlush(new ProfileImageAttachment(accountId, storageId, key, fingerprint, Instant.now()));
    }

    public ProfileImageAttachment publish(UUID id) {
        var attachment = attachments.findById(id).orElseThrow(MediaException::notFound);
        var customer = lockCustomer(attachment.getAccountId());
        ensureActive(customer);
        entityManager.refresh(attachment);
        if (attachment.getState() == ProfileImageState.PUBLISHED) { return attachment; }
        if (attachment.getState() != ProfileImageState.STAGED) { throw MediaException.conflict(); }
        lifecycle.retire(customer.getProfileImageAttachmentId());
        customer.attachProfileImage(attachment.getId(), Instant.now());
        attachment.publish();
        return attachments.saveAndFlush(attachment);
    }

    public void clear(UUID accountId) {
        var customer = lockCustomer(accountId);
        ensureActive(customer);
        lifecycle.cancelStaged(accountId);
        lifecycle.retire(customer.getProfileImageAttachmentId());
        customer.clearProfileImage(Instant.now());
    }

    public boolean retireStaged(UUID id) {
        var attachment = lockedAttachment(id);
        if (attachment.getState() != ProfileImageState.STAGED) { return false; }
        attachment.retire(Instant.now());
        return true;
    }

    public boolean retireIfInactive(UUID id) {
        var attachment = lockedAttachment(id);
        var customer = customers.findByAccountId(attachment.getAccountId()).orElseThrow(CustomerException::customerNotFound);
        if (attachment.getState() == ProfileImageState.STAGED && customer.getStatus() != CustomerStatus.ACTIVE) {
            attachment.retire(Instant.now());
            return true;
        }
        return false;
    }

    public void reschedule(UUID id, Instant nextAttempt, boolean deleted) {
        var attachment = lockedAttachment(id);
        if (deleted && attachment.getState() == ProfileImageState.DELETE_PENDING) { attachment.deleted(); }
        attachment.retryLater(nextAttempt);
    }

    @Transactional(readOnly = true)
    public List<ProfileImageAttachment> due() {
        return attachments.findByStateInAndRetryAtLessThanEqualOrderByRetryAtAsc(
                List.of(ProfileImageState.STAGED, ProfileImageState.DELETE_PENDING),
                Instant.now(), PageRequest.of(0, 50));
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse response(UUID accountId) {
        var customer = customers.findByAccountId(accountId).orElseThrow(CustomerException::customerNotFound);
        ensureActive(customer);
        return CustomerProfileResponse.from(customer);
    }

    @Transactional(readOnly = true)
    public StoredObjectReference visible(UUID accountId, UUID mediaId) {
        var status = customers.findStatusByAccountId(accountId).orElseThrow(CustomerException::customerNotFound);
        if (status != CustomerStatus.ACTIVE) { throw CustomerException.customerInactive(); }
        var objectId = attachments.findVisibleObject(accountId, mediaId, ProfileImageState.PUBLISHED, CustomerStatus.ACTIVE)
                .orElseThrow(MediaException::notFound);
        return new StoredObjectReference(objectId, "customer", "PROFILE_IMAGE", accountId);
    }

    public static StoredObjectReference reference(ProfileImageAttachment attachment) {
        return new StoredObjectReference(attachment.getStorageObjectId(), "customer", "PROFILE_IMAGE", attachment.getAccountId());
    }

    private ProfileImageAttachment lockedAttachment(UUID id) {
        var attachment = attachments.findById(id).orElseThrow(MediaException::notFound);
        lockCustomer(attachment.getAccountId());
        entityManager.refresh(attachment);
        return attachment;
    }
    private Customer lockCustomer(UUID accountId) {
        var customer = customers.findByAccountIdForUpdate(accountId).orElseThrow(CustomerException::customerNotFound);
        entityManager.refresh(customer);
        return customer;
    }
    private static void ensureActive(Customer customer) {
        if (customer.getStatus() != CustomerStatus.ACTIVE) { throw CustomerException.customerInactive(); }
    }
}
