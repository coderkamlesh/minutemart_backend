package com.minutemart.quickcommerce.order.internal.entity;

import com.minutemart.quickcommerce.cart.api.CartCheckout;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.ReservationResult;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.Status;
import com.minutemart.quickcommerce.order.api.OrderDeliveryApi.Destination;
import com.minutemart.quickcommerce.order.api.OrderNotificationApi.Recipient;
import com.minutemart.quickcommerce.order.api.OrderPickApi.ClaimResult;
import com.minutemart.quickcommerce.order.api.OrderPickApi.PickSource;
import com.minutemart.quickcommerce.order.internal.dto.CheckoutRequest;
import com.minutemart.quickcommerce.order.internal.dto.OrderHistory;
import com.minutemart.quickcommerce.order.internal.dto.OrderResponse;
import com.minutemart.quickcommerce.order.internal.dto.OrderWork;
import com.minutemart.quickcommerce.order.internal.enums.OrderError;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import com.minutemart.quickcommerce.order.internal.enums.PaymentDecision;
import com.minutemart.quickcommerce.order.internal.enums.RefundStatus;
import com.minutemart.quickcommerce.order.internal.exception.OrderException;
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
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "customer_order", schema = "\"order\"")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CustomerOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Getter
    private UUID id;
    @Version
    private Long version;
    @Column(name = "customer_id", updatable = false)
    private UUID customerId;
    @Column(name = "checkout_key", updatable = false)
    private String checkoutKey;
    @Column(name = "cart_revision", updatable = false)
    private Long cartRevision;
    @Column(name = "cart_id", updatable = false)
    private UUID cartId;
    @Column(name = "fingerprint", updatable = false)
    private String fingerprint;
    @Column(name = "address_id", updatable = false)
    private UUID addressId;
    @Column(name = "store_id", updatable = false)
    @Getter
    private UUID storeId;
    @Column(name = "currency", updatable = false)
    private String currency;
    @Column(name = "subtotal", updatable = false)
    private BigDecimal subtotal;
    @Column(name = "discount_total", updatable = false)
    private BigDecimal discountTotal;
    @Column(name = "delivery_fee", updatable = false)
    private BigDecimal deliveryFee;
    @Column(name = "handling_fee", updatable = false)
    private BigDecimal handlingFee;
    @Column(name = "total", updatable = false)
    private BigDecimal total;
    @Column(name = "quote_time", updatable = false)
    private Instant quoteTime;
    @Column(name = "coverage_revision", updatable = false)
    private Long coverageRevision;
    @Column(name = "recipient_name", updatable = false)
    private String recipientName;
    @Column(name = "recipient_phone", updatable = false)
    private String recipientPhone;
    @Column(name = "address_line1", updatable = false)
    private String addressLine1;
    @Column(name = "address_line2", updatable = false)
    private String addressLine2;
    @Column(name = "landmark", updatable = false)
    private String landmark;
    @Column(name = "city", updatable = false)
    private String city;
    @Column(name = "state", updatable = false)
    private String state;
    @Column(name = "postal_code", updatable = false)
    private String postalCode;
    @Column(name = "country_code", updatable = false)
    private String countryCode;
    @Column(name = "latitude", updatable = false)
    private BigDecimal latitude;
    @Column(name = "longitude", updatable = false)
    private BigDecimal longitude;
    @Column(name = "delivery_instructions", updatable = false)
    private String deliveryInstructions;
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;
    @Column(name = "reservation_id")
    private UUID reservationId;
    @Column(name = "expires_at")
    private Instant expiresAt;
    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "awaiting_at")
    private Instant awaitingAt;
    @Column(name = "intent_at")
    private Instant intentAt;
    @Column(name = "finished_at")
    private Instant finishedAt;
    @Column(name = "reconcile_at")
    private Instant reconcileAt;
    @Column(name = "returned_at")
    private Instant returnedAt;
    @Column(name = "claim_id")
    private UUID claimId;
    @Column(name = "cart_pending")
    private boolean cartPending;
    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status")
    private RefundStatus refundStatus = RefundStatus.NONE;

    @Column(name = "pick_task_id")
    private UUID pickTaskId;
    @Column(name = "picker_account_id")
    private UUID pickerAccountId;
    @Column(name = "pick_claimed_at")
    private Instant pickClaimedAt;

    public CustomerOrder(UUID customerId, CheckoutRequest request, CartCheckout quote, Instant now) {
        if (!quote.valid() || quote.lines().isEmpty() || quote.address() == null
                || !quote.address().id().equals(quote.addressId())
                || !request.cartId().equals(quote.cartId()) || request.expectedRevision() != quote.revision()
                || !request.fingerprint().equals(quote.fingerprint())) {
            throw new OrderException(OrderError.QUOTE_CHANGED);
        }
        this.customerId = customerId;
        checkoutKey = request.checkoutKey();
        cartRevision = quote.revision();
        cartId = quote.cartId();
        fingerprint = quote.fingerprint();
        addressId = quote.addressId();
        storeId = quote.storeId();
        currency = quote.currency();
        subtotal = quote.subtotal();
        discountTotal = quote.discountTotal();
        deliveryFee = quote.deliveryFee();
        handlingFee = quote.handlingFee();
        total = quote.total();
        quoteTime = quote.quoteTime();
        coverageRevision = quote.coverageRevision();
        var address = quote.address();
        recipientName = address.recipientName();
        recipientPhone = address.recipientPhone();
        addressLine1 = address.addressLine1();
        addressLine2 = address.addressLine2();
        landmark = address.landmark();
        city = address.city();
        state = address.state();
        postalCode = address.postalCode();
        countryCode = address.countryCode();
        latitude = address.latitude();
        longitude = address.longitude();
        deliveryInstructions = address.deliveryInstructions();
        createdAt = now;
        nextAttemptAt = now;
        status = OrderStatus.RESERVING;
    }

    public void requireSameRequest(CheckoutRequest request) {
        if (!cartId.equals(request.cartId()) || !cartRevision.equals(request.expectedRevision())
                || !fingerprint.equals(request.fingerprint())) {
            throw new OrderException(OrderError.CHECKOUT_KEY_CONFLICT);
        }
    }

    public boolean claim(Instant now) {
        if (status != OrderStatus.RESERVING || nextAttemptAt.isAfter(now)) {
            return false;
        }
        nextAttemptAt = now.plusSeconds(30);
        return true;
    }

    public boolean canStartHold(Instant now) {
        return createdAt.plusSeconds(900).isAfter(now);
    }

    public void recordHold(ReservationResult hold, Instant now) {
        if (!id.equals(hold.orderId()) || !storeId.equals(hold.storeId()) || hold.status() == Status.CONFIRMED) {
            throw new IllegalStateException("Unexpected checkout reservation");
        }
        if (status != OrderStatus.RESERVING) {
            return;
        }
        reservationId = hold.id();
        expiresAt = hold.expiresAt();
        nextAttemptAt = null;
        status = hold.status() == Status.ACTIVE && expiresAt.isAfter(now)
                ? OrderStatus.AWAITING_PAYMENT : OrderStatus.EXPIRED;
        if (status == OrderStatus.AWAITING_PAYMENT) {
            awaitingAt = now;
        } else {
            finishedAt = now;
        }
        reconcileAt = now;
    }

    public void finishWithoutHold(Instant now) {
        if (status == OrderStatus.RESERVING) {
            status = canStartHold(now) ? OrderStatus.STOCK_UNAVAILABLE : OrderStatus.EXPIRED;
            nextAttemptAt = null;
            finishedAt = now;
        }
    }

    public void cancel(UUID owner, Instant now) {
        if (!customerId.equals(owner)) {
            throw new OrderException(OrderError.ORDER_NOT_FOUND);
        }
        if (status == OrderStatus.CANCELLING || status == OrderStatus.CANCELLED) {
            return;
        }
        if (status != OrderStatus.AWAITING_PAYMENT || !expiresAt.isAfter(now)) {
            throw new OrderException(OrderError.CANCELLATION_CLOSED);
        }
        status = OrderStatus.CANCELLING;
        intentAt = now;
        wake(now);
    }

    public void returnPackage(Instant now) {
        if (status != OrderStatus.CONFIRMED) {
            return;
        }
        status = OrderStatus.RETURNED;
        returnedAt = now;
        wake(now);
    }

    public void wake(Instant now) {
        if (reservationId != null) {
            claimId = null;
            reconcileAt = now;
        }
    }

    public boolean claimWorkflow(Instant now) {
        if (reconcileAt == null || reconcileAt.isAfter(now)) {
            return false;
        }
        claimId = UUID.randomUUID();
        reconcileAt = now.plusSeconds(30);
        return true;
    }

    public boolean ownsClaim(UUID token) {
        return token != null && token.equals(claimId);
    }

    public OrderWork work() {
        return OrderWork.builder().orderId(id).claimId(claimId).status(status).reservationId(reservationId)
                .storeId(storeId).expiresAt(expiresAt).total(total).currency(currency).cartPending(cartPending)
                .customerId(customerId).cartId(cartId).revision(cartRevision).build();
    }

    public void decide(PaymentDecision decision, Instant now) {
        if (status != OrderStatus.AWAITING_PAYMENT) {
            return;
        }
        if (!expiresAt.isAfter(now)) {
            status = OrderStatus.EXPIRED;
            finishedAt = expiresAt;
        } else if (decision != PaymentDecision.WAIT) {
            status = decision == PaymentDecision.CONFIRM ? OrderStatus.CONFIRMING : OrderStatus.CANCELLING;
            intentAt = now;
        }
    }

    public boolean settle(ReservationResult hold, Instant now) {
        if (!reservationId.equals(hold.id()) || !id.equals(hold.orderId()) || !storeId.equals(hold.storeId())) {
            throw new IllegalStateException("Reservation ownership mismatch");
        }
        if (status == OrderStatus.CONFIRMING && hold.status() == Status.CONFIRMED) {
            status = OrderStatus.CONFIRMED;
            finishedAt = now;
            cartPending = true;
            return true;
        }
        if (hold.status() != Status.EXPIRED && hold.status() != Status.RELEASED) {
            throw new IllegalStateException("Reservation outcome unresolved");
        }
        if (status == OrderStatus.CANCELLING) {
            status = OrderStatus.CANCELLED;
        } else if (status == OrderStatus.CONFIRMING || status == OrderStatus.AWAITING_PAYMENT) {
            status = OrderStatus.EXPIRED;
        } else {
            throw new IllegalStateException("No reservation decision pending");
        }
        finishedAt = now;
        return false;
    }

    public void finishWorkflow(RefundStatus refunds, Instant now) {
        refundStatus = refunds;
        cartPending = false;
        claimId = null;
        reconcileAt = refunds == RefundStatus.PENDING ? now.plusSeconds(60) : null;
        if (status == OrderStatus.AWAITING_PAYMENT) {
            reconcileAt = expiresAt.isBefore(now.plusSeconds(30)) ? expiresAt : now.plusSeconds(30);
        }
    }

    public Optional<Recipient> notificationRecipient() {
        if (recipientPhone == null || recipientPhone.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new Recipient(recipientName, recipientPhone));
    }

    public Optional<Destination> deliveryDestination() {
        if (status != OrderStatus.CONFIRMED || pickTaskId == null) {
            return Optional.empty();
        }
        return Optional.of(Destination.builder()
                .addressLine1(addressLine1).addressLine2(addressLine2).landmark(landmark)
                .city(city).state(state).postalCode(postalCode).countryCode(countryCode)
                .latitude(latitude).longitude(longitude).deliveryInstructions(deliveryInstructions).build());
    }

    public Optional<PickSource> pickSource() {
        if (status != OrderStatus.CONFIRMED || finishedAt == null) {
            return Optional.empty();
        }
        return Optional.of(new PickSource(id, storeId, reservationId, finishedAt.plusSeconds(900)));
    }

    public ClaimResult claimPick(UUID store, UUID reservation, UUID task, UUID account, Instant now) {
        var source = pickSource();
        if (source.isEmpty() || !storeId.equals(store) || !reservationId.equals(reservation)
                || task == null || account == null) {
            return ClaimResult.REJECTED;
        }
        if (pickTaskId != null) {
            return pickTaskId.equals(task) && pickerAccountId.equals(account)
                    ? ClaimResult.GRANTED : ClaimResult.REJECTED;
        }
        if (!source.get().deadline().isAfter(now)) {
            return ClaimResult.REJECTED;
        }
        pickTaskId = task;
        pickerAccountId = account;
        pickClaimedAt = now;
        return ClaimResult.GRANTED;
    }

    public OrderHistory history(Instant now) {
        var entries = new ArrayList<OrderHistory.Entry>();
        entries.add(new OrderHistory.Entry(OrderStatus.RESERVING, createdAt));
        if (awaitingAt != null || status == OrderStatus.AWAITING_PAYMENT || intentAt != null) {
            entries.add(new OrderHistory.Entry(OrderStatus.AWAITING_PAYMENT, awaitingAt));
        }
        if (intentAt != null) {
            boolean cancelled = status == OrderStatus.CANCELLING || status == OrderStatus.CANCELLED;
            entries.add(new OrderHistory.Entry(cancelled ? OrderStatus.CANCELLING : OrderStatus.CONFIRMING, intentAt));
        }
        var current = response(now).status();
        if (current != OrderStatus.RESERVING && current != OrderStatus.AWAITING_PAYMENT
                && current != OrderStatus.CONFIRMING && current != OrderStatus.CANCELLING) {
            var at = current == OrderStatus.RETURNED ? returnedAt
                    : status == OrderStatus.AWAITING_PAYMENT ? expiresAt : finishedAt;
            entries.add(new OrderHistory.Entry(current, at));
        }
        return new OrderHistory(id, refundStatus, entries);
    }

    public OrderResponse response(Instant now) {
        var current = status == OrderStatus.AWAITING_PAYMENT && !expiresAt.isAfter(now)
                ? OrderStatus.EXPIRED : status;
        return new OrderResponse(id, current, expiresAt);
    }
}
