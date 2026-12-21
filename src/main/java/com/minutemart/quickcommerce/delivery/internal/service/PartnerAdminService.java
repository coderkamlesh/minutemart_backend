package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.events.DeliveryPartnerChanged;
import com.minutemart.quickcommerce.delivery.internal.dto.PartnerPage;
import com.minutemart.quickcommerce.delivery.internal.dto.PartnerResponse;
import com.minutemart.quickcommerce.delivery.internal.dto.PartnerStatusRequest;
import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryPartner;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerErrorCode;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.PartnerException;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.identity.api.DeliveryPartnerAccountApi;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class PartnerAdminService {
    private final DeliveryPartnerAccountApi accounts;
    private final StoreOperationsApi stores;
    private final DeliveryPartnerRepository partners;
    private final ApplicationEventPublisher events;

    public PartnerResponse approve(UUID storeId, UUID accountId, UUID actor, Set<String> roles) {
        requireAccess(storeId, roles);
        if (!accounts.lockAndCheckActive(accountId)) {
            throw new PartnerException(HttpStatus.CONFLICT, PartnerErrorCode.PARTNER_ACCOUNT_INELIGIBLE);
        }
        var current = partners.findByAccountId(accountId);
        if (current.isEmpty()) {
            return save(new DeliveryPartner(storeId, accountId, actor));
        }
        if (!current.get().getStoreId().equals(storeId)) {
            throw new PartnerException(HttpStatus.CONFLICT, PartnerErrorCode.PARTNER_STORE_CONFLICT);
        }
        return PartnerResponse.from(current.get());
    }

    public PartnerResponse changeStatus(UUID storeId, UUID accountId, UUID actor, Set<String> roles,
            PartnerStatusRequest request) {
        requireAccess(storeId, roles);
        boolean active = accounts.lockAndCheckActive(accountId);
        var partner = partners.findByAccountId(accountId)
                .filter(row -> row.getStoreId().equals(storeId))
                .orElseThrow(() -> new PartnerException(HttpStatus.NOT_FOUND, PartnerErrorCode.PARTNER_NOT_FOUND));
        if (request.status() == PartnerStatus.ACTIVE && !active) {
            throw new PartnerException(HttpStatus.CONFLICT, PartnerErrorCode.PARTNER_ACCOUNT_INELIGIBLE);
        }
        return partner.changeStatus(request.status(), request.version(), actor)
                ? save(partner) : PartnerResponse.from(partner);
    }

    @Transactional(readOnly = true)
    public PartnerPage list(UUID storeId, Set<String> roles, int page, int size) {
        requireAccess(storeId, roles);
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new PartnerException(HttpStatus.BAD_REQUEST, PartnerErrorCode.PARTNER_PAGE_INVALID);
        }
        var rows = partners.findByStoreIdOrderByIdAsc(storeId, PageRequest.of(page, size));
        return new PartnerPage(rows.getContent().stream().map(PartnerResponse::from).toList(),
                page, size, rows.getTotalElements());
    }

    private void requireAccess(UUID storeId, Set<String> roles) {
        if (!roles.contains("ADMIN")) {
            throw new PartnerException(HttpStatus.FORBIDDEN, PartnerErrorCode.PARTNER_ADMIN_REQUIRED);
        }
        if (!stores.exists(storeId)) {
            throw new PartnerException(HttpStatus.NOT_FOUND, PartnerErrorCode.PARTNER_STORE_NOT_FOUND);
        }
    }

    private PartnerResponse save(DeliveryPartner partner) {
        var saved = partners.saveAndFlush(partner);
        events.publishEvent(new DeliveryPartnerChanged(saved.getId(), saved.getAccountId(), saved.getVersion()));
        return PartnerResponse.from(saved);
    }
}
