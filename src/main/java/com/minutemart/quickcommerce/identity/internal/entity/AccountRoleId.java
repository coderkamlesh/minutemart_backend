package com.minutemart.quickcommerce.identity.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountRoleId implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "role_id", nullable = false, updatable = false)
    private UUID roleId;

    public AccountRoleId(UUID accountId, UUID roleId) {
        this.accountId = Objects.requireNonNull(accountId, "Account ID is required.");
        this.roleId = Objects.requireNonNull(roleId, "Role ID is required.");
    }
}
