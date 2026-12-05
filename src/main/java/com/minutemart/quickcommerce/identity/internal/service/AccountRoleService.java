package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AccountRoleService {

    private final AccountRoleRepository accountRoleRepository;

    List<RoleName> findRoles(UUID accountId) {
        return accountRoleRepository.findAllByAccountId(accountId).stream()
                .map(AccountRole::getRole)
                .toList();
    }

    List<RoleName> findOrAssignCustomerRole(UUID accountId) {
        List<RoleName> roles = findRoles(accountId);
        if (roles.isEmpty()) {
            accountRoleRepository.save(new AccountRole(accountId, RoleName.CUSTOMER));
            return List.of(RoleName.CUSTOMER);
        }
        return roles;
    }
}
