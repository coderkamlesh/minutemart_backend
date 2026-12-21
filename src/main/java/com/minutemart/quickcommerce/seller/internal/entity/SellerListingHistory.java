package com.minutemart.quickcommerce.seller.internal.entity;

import com.minutemart.quickcommerce.seller.internal.enums.ListingAction;
import com.minutemart.quickcommerce.seller.internal.enums.ListingActor;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "seller_listing_history", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SellerListingHistory {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "listing_id", nullable = false)
    private UUID listingId;

    @Column(name = "listing_version", nullable = false)
    private long listingVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 24)
    private ListingAction action;

    @Column(name = "seller_sku_code", nullable = false, length = 80)
    private String sellerSkuCode;

    @Column(name = "proposed_supply_price", nullable = false, precision = 16, scale = 2)
    private BigDecimal proposedSupplyPrice;

    @Column(name = "approved_supply_price", precision = 16, scale = 2)
    private BigDecimal approvedSupplyPrice;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "minimum_order_quantity", nullable = false)
    private int minimumOrderQuantity;

    @Column(name = "lead_time_days", nullable = false)
    private int leadTimeDays;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private ListingStatus status;

    @Column(name = "changed_by", nullable = false)
    private UUID changedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, length = 12)
    private ListingActor actorType;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public SellerListingHistory(SellerListing listing, ListingAction action, UUID actor, ListingActor actorType) {
        listingId = listing.getId();
        listingVersion = listing.getVersion();
        this.action = action;
        sellerSkuCode = listing.getSellerSkuCode();
        proposedSupplyPrice = listing.getProposedSupplyPrice();
        approvedSupplyPrice = listing.getApprovedSupplyPrice();
        currency = listing.getCurrency();
        minimumOrderQuantity = listing.getMinimumOrderQuantity();
        leadTimeDays = listing.getLeadTimeDays();
        status = listing.getStatus();
        changedBy = actor;
        this.actorType = actorType;
        reason = switch (action) {
            case REJECTED, PRICE_REJECTED -> listing.getRejectionReason();
            case DEACTIVATED -> listing.getDeactivationReason();
            default -> null;
        };
        createdAt = listing.getUpdatedAt();
    }
}
