package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.api.SellerRoleApi;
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
class SellerRoleService implements SellerRoleApi {
    private final AccountRepository accounts;
    private final AccountRoleRepository roles;

    @Override
    @Transactional
    public void grantSellerRole(UUID ownerAccountId) {
        var account = accounts.findByIdForUpdate(ownerAccountId)
                .orElseThrow(() -> new IllegalStateException("Seller owner account not found."));
        if (!account.isActive()) {
            throw new IllegalStateException("Seller owner account is inactive.");
        }
        if (!roles.existsByAccountIdAndRole(ownerAccountId, RoleName.SELLER)) {
            roles.save(new AccountRole(ownerAccountId, RoleName.SELLER));
        }
    }
}
