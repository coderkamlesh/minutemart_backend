package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.api.DeliveryPartnerAccountApi;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class DeliveryPartnerAccountService implements DeliveryPartnerAccountApi {
    private final AccountRepository accounts;
    private final AccountRoleRepository roles;

    @Override
    @Transactional
    public boolean lockAndCheckActive(UUID accountId) {
        return accounts.findByIdForUpdate(accountId).map(account -> account.isActive()).orElse(false);
    }

    @Override
    @Transactional
    public void reconcilePartnerRole(UUID accountId, boolean approved) {
        boolean active = lockAndCheckActive(accountId);
        var existing = roles.findAllByAccountId(accountId).stream()
                .filter(role -> role.getRole() == RoleName.DELIVERY_PARTNER)
                .findFirst();
        if (!approved) {
            existing.ifPresent(roles::delete);
        } else if (existing.isEmpty()) {
            if (!active) {
                throw new IllegalStateException("Cannot grant delivery access to an inactive account.");
            }
            roles.save(new AccountRole(accountId, RoleName.DELIVERY_PARTNER));
        }
    }
}
