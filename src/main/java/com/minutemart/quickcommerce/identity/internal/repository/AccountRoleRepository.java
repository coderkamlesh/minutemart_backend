package com.minutemart.quickcommerce.identity.internal.repository;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRoleRepository extends JpaRepository<AccountRole, UUID> {

    List<AccountRole> findAllByAccountId(UUID accountId);

    boolean existsByAccountIdAndRole(UUID accountId, RoleName role);
}
