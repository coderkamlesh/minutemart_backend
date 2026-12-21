package com.minutemart.quickcommerce.delivery.internal.entity;

import com.minutemart.quickcommerce.delivery.internal.enums.PartnerErrorCode;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.PartnerException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "partner", schema = "delivery")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryPartner {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PartnerStatus status;

    @Column(name = "changed_by", nullable = false)
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    @Version
    private long version;

    public DeliveryPartner(UUID storeId, UUID accountId, UUID actor) {
        this.storeId = storeId;
        this.accountId = accountId;
        recordStatus(PartnerStatus.ACTIVE, actor);
    }

    public boolean changeStatus(PartnerStatus target, long expectedVersion, UUID actor) {
        if (version != expectedVersion) {
            throw new PartnerException(HttpStatus.CONFLICT, PartnerErrorCode.PARTNER_VERSION_CONFLICT);
        }
        if (status == target) {
            return false;
        }
        recordStatus(target, actor);
        return true;
    }

    private void recordStatus(PartnerStatus target, UUID actor) {
        status = target;
        changedBy = actor;
        changedAt = Instant.now();
    }
}
