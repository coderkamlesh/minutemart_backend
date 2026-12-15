package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.seller.api.ProcurementSnapshot;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "purchase_order", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "purchase_order_number", nullable = false, updatable = false, length = 39)
    private String purchaseOrderNumber;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false, length = 64)
    private String requestHash;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "seller_code", nullable = false, updatable = false, length = 36)
    private String sellerCode;

    @Column(name = "legal_name", nullable = false, updatable = false, length = 200)
    private String legalName;

    @Column(name = "gst_number", updatable = false, length = 15)
    private String gstNumber;

    @Column(name = "address_line_1", nullable = false, updatable = false, length = 255)
    private String addressLine1;

    @Column(name = "address_line_2", updatable = false, length = 255)
    private String addressLine2;

    @Column(nullable = false, updatable = false, length = 100)
    private String city;

    @Column(nullable = false, updatable = false, length = 100)
    private String state;

    @Column(name = "postal_code", nullable = false, updatable = false, length = 6)
    private String postalCode;

    @Column(name = "country_code", nullable = false, updatable = false, length = 2)
    private String countryCode;

    @Column(name = "agreement_id", nullable = false, updatable = false)
    private UUID agreementId;

    @Column(name = "agreement_number", nullable = false, updatable = false, length = 40)
    private String agreementNumber;

    @Column(name = "agreement_version", nullable = false, updatable = false)
    private long agreementVersion;

    @Column(name = "payment_cycle_days", nullable = false, updatable = false)
    private int paymentCycleDays;

    @Column(name = "payment_due_basis", nullable = false, updatable = false, length = 32)
    private String paymentDueBasis;

    @Column(name = "ownership_transfer_point", nullable = false, updatable = false, length = 32)
    private String ownershipTransferPoint;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_until", nullable = false, updatable = false)
    private LocalDate effectiveUntil;

    @Column(name = "prepared_at", nullable = false, updatable = false)
    private Instant preparedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PurchaseOrderStatus status;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(nullable = false, updatable = false, precision = 30, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "tax_amount", nullable = false, updatable = false, precision = 30, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "total_amount", nullable = false, updatable = false, precision = 30, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "ordered_at", nullable = false, updatable = false)
    private Instant orderedAt;

    @Column(name = "expected_delivery_at", nullable = false, updatable = false)
    private Instant expectedDeliveryAt;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    public PurchaseOrder(UUID warehouseId, String key, String hash, Instant expectedDeliveryAt,
            ProcurementSnapshot snapshot, UUID actor) {
        this.warehouseId = warehouseId;
        purchaseOrderNumber = "PO-" + UUID.randomUUID();
        idempotencyKey = key;
        requestHash = hash;
        var supplier = snapshot.supplier();
        sellerId = supplier.sellerId();
        sellerCode = supplier.sellerCode();
        legalName = supplier.legalName();
        gstNumber = supplier.gstNumber();
        var address = supplier.registeredAddress();
        addressLine1 = address.addressLine1();
        addressLine2 = address.addressLine2();
        city = address.city();
        state = address.state();
        postalCode = address.postalCode();
        countryCode = address.countryCode();
        var agreement = snapshot.agreement();
        agreementId = agreement.agreementId();
        agreementNumber = agreement.agreementNumber();
        agreementVersion = agreement.version();
        paymentCycleDays = agreement.paymentCycleDays();
        paymentDueBasis = agreement.paymentDueBasis();
        ownershipTransferPoint = agreement.ownershipTransferPoint();
        effectiveFrom = agreement.effectiveFrom();
        effectiveUntil = agreement.effectiveUntil();
        preparedAt = snapshot.preparedAt();
        status = PurchaseOrderStatus.ISSUED;
        currency = snapshot.currency();
        subtotal = snapshot.subtotal();
        taxAmount = BigDecimal.ZERO;
        totalAmount = subtotal;
        orderedAt = Instant.now();
        if (!expectedDeliveryAt.isAfter(orderedAt)) {
            throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.PURCHASE_ORDER_DELIVERY_INVALID);
        }
        this.expectedDeliveryAt = expectedDeliveryAt;
        createdBy = actor;
        updatedBy = actor;
        updatedAt = orderedAt;
    }

    public void requireMatchingRequest(String hash) {
        if (!requestHash.equals(hash)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.PURCHASE_ORDER_KEY_CONFLICT);
        }
    }

    public void recordReceipt(UUID actor, Instant receivedAt) {
        if (status != PurchaseOrderStatus.ISSUED && status != PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RECEIPT_ORDER_INVALID);
        }
        status = PurchaseOrderStatus.PARTIALLY_RECEIVED;
        updatedBy = actor;
        updatedAt = receivedAt;
    }

    public void requireTransition(PurchaseOrderStatus target) {
        boolean allowed = switch (status) {
            case ISSUED -> target == PurchaseOrderStatus.ON_HOLD || target == PurchaseOrderStatus.CANCELLED;
            case ON_HOLD -> target == PurchaseOrderStatus.ISSUED || target == PurchaseOrderStatus.CANCELLED;
            default -> false;
        };
        if (!allowed) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.PURCHASE_ORDER_TRANSITION_INVALID);
        }
    }

    public void changeStatus(PurchaseOrderStatus target, String reason, UUID actor) {
        requireTransition(target);
        if (target != PurchaseOrderStatus.ISSUED && (reason == null || reason.isBlank())) {
            throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.PURCHASE_ORDER_REASON_REQUIRED);
        }
        status = target;
        updatedBy = actor;
        updatedAt = Instant.now();
    }

    public void recordInspection(List<PurchaseOrderItem> items, UUID inspector, Instant inspectedAt) {
        if (status != PurchaseOrderStatus.PARTIALLY_RECEIVED || items.isEmpty()
                || items.stream().anyMatch(item -> !id.equals(item.getPurchaseOrderId()))) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.INSPECTION_ORDER_INVALID);
        }
        updateCompletion(items, inspector, inspectedAt);
    }

    public void recordCredit(List<PurchaseOrderItem> items, UUID actor, Instant now) {
        if (status != PurchaseOrderStatus.PARTIALLY_RECEIVED || items.isEmpty()
                || items.stream().anyMatch(item -> !id.equals(item.getPurchaseOrderId()))) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_CREDIT_INVALID);
        }
        updateCompletion(items, actor, now);
    }

    private void updateCompletion(List<PurchaseOrderItem> items, UUID actor, Instant now) {
        if (items.stream().allMatch(PurchaseOrderItem::isFullyAccepted)) {
            status = PurchaseOrderStatus.RECEIVED;
        } else if (items.stream().allMatch(PurchaseOrderItem::isSettled)) {
            status = PurchaseOrderStatus.CLOSED;
        }
        updatedBy = actor;
        updatedAt = now;
    }
}
