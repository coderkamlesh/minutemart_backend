package com.minutemart.quickcommerce.identity.internal.entity;

import com.minutemart.quickcommerce.identity.api.RoleName;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "account_role",
        schema = "identity",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_account_role_account_role",
                columnNames = {"account_id", "role"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountRole {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, updatable = false, length = 64)
    private RoleName role;

    public AccountRole(UUID accountId, RoleName role) {
        this.accountId = Objects.requireNonNull(accountId, "Account ID is required.");
        this.role = Objects.requireNonNull(role, "Role is required.");
    }
}
