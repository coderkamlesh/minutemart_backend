package com.minutemart.quickcommerce.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.api.SellerRoleApi;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test")
@ActiveProfiles("dev")
@Transactional
class SellerRoleIntegrationTests {
    @Autowired private SellerRoleApi grants;
    @Autowired private AccountRepository accounts;
    @Autowired private AccountRoleRepository roles;

    @Test
    void duplicateDeliveryGrantsOneRoleAndPreservesCustomerAccess() {
        var owner = accounts.saveAndFlush(new Account(UUID.randomUUID() + "@example.test", null, null));
        roles.saveAndFlush(new AccountRole(owner.getId(), RoleName.CUSTOMER));
        grants.grantSellerRole(owner.getId());
        grants.grantSellerRole(owner.getId());
        assertThat(roles.findAllByAccountId(owner.getId()).stream().map(AccountRole::getRole).toList())
                .containsExactlyInAnyOrder(RoleName.CUSTOMER, RoleName.SELLER);
    }
}
