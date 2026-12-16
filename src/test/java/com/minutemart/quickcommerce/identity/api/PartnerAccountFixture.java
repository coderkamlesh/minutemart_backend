package com.minutemart.quickcommerce.identity.api;

import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;

/** Test-only account lifecycle; identity retains ownership of its data. */
public abstract class PartnerAccountFixture {
    @Autowired private AccountRepository accounts;
    @Autowired private AccountRoleRepository roles;

    protected UUID createCustomer() {
        var account = accounts.saveAndFlush(new Account(UUID.randomUUID() + "@example.test", null, null));
        roles.saveAndFlush(new AccountRole(account.getId(), RoleName.CUSTOMER));
        return account.getId();
    }

    protected boolean hasRole(UUID id, RoleName role) {
        return roles.findAllByAccountId(id).stream().anyMatch(row -> row.getRole() == role);
    }

    protected void removeCustomer(UUID id) {
        accounts.deleteById(id);
    }
}
