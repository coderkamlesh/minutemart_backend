package com.minutemart.quickcommerce.seller.internal.entity;

import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "seller_status_history", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SellerStatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "seller_id", nullable = false) private UUID sellerId;
    @Enumerated(EnumType.STRING) @Column(name = "previous_status", nullable = false, length = 32)
    private SellerStatus previousStatus;
    @Enumerated(EnumType.STRING) @Column(name = "new_status", nullable = false, length = 32)
    private SellerStatus newStatus;
    @Column(name = "changed_by", nullable = false) private UUID changedBy;
    @Column(length = 500) private String reason;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "seller_version", nullable = false) private long sellerVersion;

    public SellerStatusHistory(Seller seller, SellerStatus previous, UUID actor) {
        sellerId = seller.getId();
        previousStatus = previous;
        newStatus = seller.getStatus();
        changedBy = actor;
        createdAt = seller.getUpdatedAt();
        sellerVersion = seller.getVersion();
        reason = switch (newStatus) {
            case REJECTED -> seller.getRejectionReason();
            case SUSPENDED -> seller.getSuspensionReason();
            default -> null;
        };
    }
}
