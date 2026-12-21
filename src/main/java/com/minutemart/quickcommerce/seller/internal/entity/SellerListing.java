package com.minutemart.quickcommerce.seller.internal.entity;

import com.minutemart.quickcommerce.seller.internal.dto.ListingTerms;
import com.minutemart.quickcommerce.seller.internal.enums.ListingAction;
import com.minutemart.quickcommerce.seller.internal.enums.ListingActor;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "seller_listing", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SellerListing {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "seller_id", nullable = false)
    private UUID sellerId;

    @Column(name = "sku_id", nullable = false)
    private UUID skuId;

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

    @Column(name = "price_revision_pending", nullable = false)
    private boolean priceRevisionPending;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "created_by_type", nullable = false, length = 12)
    private ListingActor createdByType;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "deactivation_reason", length = 500)
    private String deactivationReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version @Column(nullable = false)
    private long version;

    public SellerListing(UUID sellerId, UUID skuId, ListingTerms terms, UUID actor, ListingActor type, Instant now) {
        this.sellerId = Objects.requireNonNull(sellerId);
        this.skuId = Objects.requireNonNull(skuId);
        createdBy = Objects.requireNonNull(actor);
        createdByType = Objects.requireNonNull(type);
        createdAt = now;
        currency = "INR";
        apply(terms, now);
        status = type == ListingActor.ADMIN ? ListingStatus.PENDING_APPROVAL : ListingStatus.DRAFT;
    }

    public void requireVersion(long expected) {
        if (version != expected) { throw conflict(); }
    }

    public ListingAction edit(ListingTerms terms, Instant now) {
        if (status != ListingStatus.DRAFT && status != ListingStatus.REJECTED) { throw conflict(); }
        apply(terms, now);
        rejectionReason = null;
        status = ListingStatus.DRAFT;
        return ListingAction.EDITED;
    }

    private void apply(ListingTerms terms, Instant now) {
        if (terms.sellerSkuCode() == null || terms.sellerSkuCode().isBlank() || terms.sellerSkuCode().length() > 80
                || terms.minimumOrderQuantity() == null || terms.minimumOrderQuantity() < 1
                || terms.leadTimeDays() == null || terms.leadTimeDays() < 0) {
            throw invalid();
        }
        proposedSupplyPrice = price(terms.proposedSupplyPrice());
        sellerSkuCode = terms.sellerSkuCode();
        minimumOrderQuantity = terms.minimumOrderQuantity();
        leadTimeDays = terms.leadTimeDays();
        updatedAt = now;
    }

    public ListingAction submit(Instant now) {
        if (status != ListingStatus.DRAFT) { throw conflict(); }
        status = ListingStatus.PENDING_APPROVAL;
        updatedAt = now;
        return ListingAction.SUBMITTED;
    }

    public ListingAction proposePrice(BigDecimal amount, Instant now) {
        if (status != ListingStatus.ACTIVE || priceRevisionPending) { throw conflict(); }
        BigDecimal proposal = price(amount);
        if (proposal.compareTo(approvedSupplyPrice) == 0) { throw invalid(); }
        proposedSupplyPrice = proposal;
        priceRevisionPending = true;
        rejectionReason = null;
        updatedAt = now;
        return ListingAction.PRICE_PROPOSED;
    }

    public ListingAction approve(UUID reviewer, BigDecimal amount, Instant now) {
        boolean revision = reviewableRevision();
        approvedSupplyPrice = price(amount);
        approvedBy = Objects.requireNonNull(reviewer);
        approvedAt = updatedAt = now;
        priceRevisionPending = false;
        rejectionReason = null;
        status = ListingStatus.ACTIVE;
        return revision ? ListingAction.PRICE_APPROVED : ListingAction.APPROVED;
    }

    public ListingAction reject(String reason, Instant now) {
        boolean revision = reviewableRevision();
        rejectionReason = reason(reason);
        if (!revision) { status = ListingStatus.REJECTED; }
        priceRevisionPending = false;
        updatedAt = now;
        return revision ? ListingAction.PRICE_REJECTED : ListingAction.REJECTED;
    }

    private boolean reviewableRevision() {
        if (status == ListingStatus.PENDING_APPROVAL) { return false; }
        if (status == ListingStatus.ACTIVE && priceRevisionPending) { return true; }
        throw conflict();
    }

    public ListingAction deactivate(String reason, Instant now) {
        if (status != ListingStatus.ACTIVE) { throw conflict(); }
        deactivationReason = reason(reason);
        priceRevisionPending = false;
        status = ListingStatus.INACTIVE;
        updatedAt = now;
        return ListingAction.DEACTIVATED;
    }

    public ListingAction reactivate(Instant now) {
        if (status != ListingStatus.INACTIVE) { throw conflict(); }
        deactivationReason = null;
        status = ListingStatus.ACTIVE;
        updatedAt = now;
        return ListingAction.REACTIVATED;
    }

    public void requirePurchasable(long expectedVersion, BigDecimal expectedPrice, int quantity) {
        requireVersion(expectedVersion);
        if (status != ListingStatus.ACTIVE) { throw conflict(); }
        if (approvedSupplyPrice.compareTo(expectedPrice) != 0) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.PURCHASE_PRICE_CHANGED);
        }
        if (quantity < minimumOrderQuantity) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.PURCHASE_BELOW_MINIMUM);
        }
    }

    private static BigDecimal price(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
                || (long) amount.precision() - amount.scale() > 14) { throw invalid(); }
        return amount.setScale(2);
    }

    private static String reason(String value) {
        if (value == null || value.isBlank() || value.length() > 500) { throw invalid(); }
        return value.strip();
    }

    private static SellerException invalid() {
        return new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.LISTING_INVALID);
    }

    private static SellerException conflict() {
        return new SellerException(HttpStatus.CONFLICT, SellerErrorCode.LISTING_CONFLICT);
    }
}
