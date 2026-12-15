package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.api.StoreStaffAccountApi;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreStaffAccountService implements StoreStaffAccountApi {
    private final AccountRepository accounts;
    private final AccountRoleRepository roles;

    @Override
    @Transactional
    public boolean lockAndCheckActive(UUID accountId) {
        return accounts.findByIdForUpdate(accountId).map(account -> account.isActive()).orElse(false);
    }

    @Override
    @Transactional
    public void reconcileStoreRoles(UUID accountId, boolean manager, boolean staff) {
        var account = accounts.findByIdForUpdate(accountId);
        if (account.isEmpty()) {
            return;
        }
        var current = roles.findAllByAccountId(accountId);
        reconcile(accountId, current, RoleName.STORE_MANAGER, manager, account.get().isActive());
        reconcile(accountId, current, RoleName.STORE_STAFF, staff, account.get().isActive());
    }

    private void reconcile(UUID accountId, List<AccountRole> current, RoleName role,
            boolean assigned, boolean active) {
        var existing = current.stream().filter(item -> item.getRole() == role).findFirst();
        if (!assigned) {
            existing.ifPresent(roles::delete);
        } else if (existing.isEmpty()) {
            if (!active) {
                throw new IllegalStateException("Cannot grant store access to an inactive account.");
            }
            roles.save(new AccountRole(accountId, role));
        }
    }
}
