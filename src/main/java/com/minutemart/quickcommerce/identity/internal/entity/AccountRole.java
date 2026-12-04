package com.minutemart.quickcommerce.identity.internal.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "account_role", schema = "identity")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountRole {

    @EmbeddedId
    private AccountRoleId id;

    public AccountRole(UUID accountId, UUID roleId) {
        this.id = new AccountRoleId(accountId, roleId);
    }
}
