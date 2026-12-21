package com.minutemart.quickcommerce.order.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.minutemart.quickcommerce.cart.api.CartAddressSnapshot;
import com.minutemart.quickcommerce.cart.api.CartApi;
import com.minutemart.quickcommerce.cart.api.CartCheckout;
import com.minutemart.quickcommerce.cart.api.CartCheckoutLine;
import com.minutemart.quickcommerce.customer.api.CustomerIdentityApi;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.ReservationResult;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.ReserveStockCommand;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.Status;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import com.minutemart.quickcommerce.order.api.OrderDeliveryApi;
import com.minutemart.quickcommerce.order.api.OrderPickApi.ClaimResult;
import com.minutemart.quickcommerce.order.api.OrderPickApi;
import com.minutemart.quickcommerce.order.internal.dto.CheckoutRequest;
import com.minutemart.quickcommerce.order.internal.dto.OrderWork;
import com.minutemart.quickcommerce.order.internal.enums.OrderError;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import com.minutemart.quickcommerce.order.internal.enums.PaymentDecision;
import com.minutemart.quickcommerce.order.internal.enums.RefundStatus;
import com.minutemart.quickcommerce.order.internal.exception.OrderException;
import com.minutemart.quickcommerce.payment.api.MockPaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentApi.Attempt;
import com.minutemart.quickcommerce.payment.api.PaymentApi.AttemptStatus;
import com.minutemart.quickcommerce.payment.api.PaymentApi.PaymentState;
import com.minutemart.quickcommerce.payment.api.PaymentApi.PaymentTerms;
import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundReason;
import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundResult;
import com.minutemart.quickcommerce.payment.api.PaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentInitiationApi;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import com.minutemart.quickcommerce.shared.response.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("dev")
class OrderCheckoutIntegrationTests {
    @Autowired private CheckoutService checkout;
    @Autowired private OrderPaymentService orderPayments;
    @MockitoSpyBean private PaymentInitiationApi initiation;
    @Autowired private OrderPickApi picks;
    @Autowired private OrderDeliveryApi deliveryOrders;
    @Autowired private OrderLifecycle lifecycle;
    @Autowired private OrderLifecycleTransactions transitions;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoSpyBean private PaymentApi payments;
    @MockitoSpyBean private ReservationRecovery recovery;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoSpyBean private CartApi carts;
    @MockitoSpyBean private CustomerIdentityApi identities;
    @MockitoSpyBean private StockReservationApi inventory;

    private final UUID account = UUID.randomUUID();
    private final UUID customer = UUID.randomUUID();
    private final UUID store = UUID.randomUUID();
    private final UUID address = UUID.randomUUID();
    private final UUID sku = UUID.randomUUID();
    private final CheckoutRequest request = new CheckoutRequest("key", UUID.randomUUID(), 3L, "a".repeat(64));
    private final Instant deadline = Instant.now().plusSeconds(120).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
    private final AtomicReference<ReservationResult> hold = new AtomicReference<>();

    @BeforeEach
    void setup() {
        // Keep the scheduled scan away from unrelated orders while inventory is stubbed.
        doAnswer(call -> null).when(recovery).recover();
        doReturn(Optional.of(customer)).when(identities).findActiveCustomerIdByAccountId(account);
        doReturn(quote()).when(carts).evaluateCheckout(customer);
        doAnswer(call -> Optional.ofNullable(hold.get())).when(inventory).getByOrderId(any());
        doAnswer(call -> reserve(call.getArgument(0))).when(inventory).reserve(any());
    }

    private ReservationResult reserve(ReserveStockCommand command) {
        assertThat(command.lines()).containsExactly(new StockReservationApi.Line(sku, 2));
        assertThat(command.idempotencyKey()).isEqualTo("order:" + command.orderId());
        var result = new ReservationResult(UUID.randomUUID(), command.orderId(), store, Status.ACTIVE, deadline);
        hold.set(result);
        return result;
    }

    @AfterEach
    void cleanup() {
        var params = Map.of("customer", customer);
        db.update("""
                DELETE FROM "order".order_item WHERE order_id IN
                    (SELECT id FROM "order".customer_order WHERE customer_id = :customer)
                """, params);
        db.update("DELETE FROM \"order\".customer_order WHERE customer_id = :customer", params);
    }

    @Test
    void replayUsesSavedIntentAndForeignCustomerCannotReadIt() {
        var order = checkout.checkout(account, request);
        assertThat(order.status()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
        assertThat(order.expiresAt()).isEqualTo(deadline);
        assertThat(checkout.checkout(account, request)).isEqualTo(order);
        verify(carts, times(1)).evaluateCheckout(customer);
        verify(inventory, times(1)).reserve(any());
        assertThat(db.queryForObject("""
                SELECT recipient_name FROM "order".customer_order WHERE id = :id
                """, Map.of("id", order.orderId()), String.class)).isEqualTo("Recipient");
        var foreign = UUID.randomUUID();
        doReturn(Optional.of(UUID.randomUUID())).when(identities).findActiveCustomerIdByAccountId(foreign);
        assertThatThrownBy(() -> checkout.get(foreign, order.orderId()))
                .isInstanceOfSatisfying(OrderException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void rejectsDriftChangedPayloadAndSecondKeyForTheSameRevision() {
        var changed = new CheckoutRequest("key", request.cartId(), 3L, "b".repeat(64));
        assertConflict(changed, OrderError.QUOTE_CHANGED);
        verify(inventory, never()).reserve(any());
        checkout.checkout(account, request);
        assertConflict(changed, OrderError.CHECKOUT_KEY_CONFLICT);
        assertConflict(new CheckoutRequest("second", request.cartId(), 3L, request.fingerprint()),
                OrderError.CART_ALREADY_ORDERED);
        verify(inventory, times(1)).reserve(any());
    }

    private void assertConflict(CheckoutRequest input, OrderError error) {
        assertThatThrownBy(() -> checkout.checkout(account, input))
                .isInstanceOfSatisfying(OrderException.class, e -> assertThat(e.getCode()).isEqualTo(error));
    }

    @Test
    void concurrentDuplicatesShareOneOrderAndOneHold() throws Exception {
        var barrier = new CyclicBarrier(2);
        doAnswer(call -> {
            barrier.await(10, TimeUnit.SECONDS);
            return quote();
        }).when(carts).evaluateCheckout(customer);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> checkout.checkout(account, request));
            var second = pool.submit(() -> checkout.checkout(account, request));
            var id = first.get(20, TimeUnit.SECONDS).orderId();
            assertThat(second.get(20, TimeUnit.SECONDS).orderId()).isEqualTo(id);
            assertThat(checkout.get(account, id).status()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
        }
        verify(inventory, times(1)).reserve(any());
    }

    @Test
    void lostReserveResponseRecoversFromInventoryWithoutReservingAgain() {
        doAnswer(call -> {
            reserve(call.getArgument(0));
            throw new IllegalStateException("Response lost");
        }).when(inventory).reserve(any());
        var pending = checkout.checkout(account, request);
        assertThat(pending.status()).isEqualTo(OrderStatus.RESERVING);
        retry(pending.orderId());
        var result = checkout.get(account, pending.orderId());
        assertThat(result.status()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
        assertThat(result.expiresAt()).isEqualTo(deadline);
        verify(inventory, times(1)).reserve(any());
    }

    @Test
    void missingHoldRetriesFromSnapshotWithoutRequoting() {
        doThrow(new IllegalStateException("Unavailable")).doAnswer(call -> reserve(call.getArgument(0)))
                .when(inventory).reserve(any());
        var pending = checkout.checkout(account, request);
        retry(pending.orderId());
        assertThat(checkout.get(account, pending.orderId()).status()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
        verify(carts, times(1)).evaluateCheckout(customer);
        verify(inventory, times(2)).reserve(any());
    }

    private void retry(UUID id) {
        db.update("""
                UPDATE "order".customer_order SET next_attempt_at = CURRENT_TIMESTAMP WHERE id = :id
                """, Map.of("id", id));
        recovery.reconcile(id);
    }

    @Test
    void elapsedInventoryDeadlineCannotEnterPayment() {
        doAnswer(call -> {
            ReserveStockCommand command = call.getArgument(0);
            return new ReservationResult(UUID.randomUUID(), command.orderId(), store,
                    Status.ACTIVE, Instant.now().minusSeconds(1));
        }).when(inventory).reserve(any());
        assertThat(checkout.checkout(account, request).status()).isEqualTo(OrderStatus.EXPIRED);
    }

    private enum StockError implements ErrorCode {
        STOCK_UNAVAILABLE;

        @Override
        public String message() {
            return "Insufficient stock";
        }
    }

    @Test
    void shortageIsTerminalForThisRevision() {
        doThrow(new BusinessException(HttpStatus.CONFLICT, StockError.STOCK_UNAVAILABLE))
                .when(inventory).reserve(any());
        var rejected = checkout.checkout(account, request);
        assertThat(rejected.status()).isEqualTo(OrderStatus.STOCK_UNAVAILABLE);
        assertThat(checkout.checkout(account, request)).isEqualTo(rejected);
        verify(inventory, times(1)).reserve(any());
    }

    @Test
    void captureConfirmsOnceAndReplayDoesNotCompleteCartTwice() {
        var id = checkout.checkout(account, request).orderId();
        captured(id, BigDecimal.valueOf(19));
        doAnswer(call -> moveHold(Status.CONFIRMED)).when(inventory).confirm(any());
        wake(id);
        wake(id);
        assertThat(checkout.get(account, id).status()).isEqualTo(OrderStatus.CONFIRMED);
        verify(inventory, times(1)).confirm(any());
        verify(carts, times(1)).completePurchasedCart(customer, request.cartId(), 3L);
        assertThat(checkout.history(account, id).timeline().stream().map(entry -> entry.status()).toList())
                .containsExactly(OrderStatus.RESERVING, OrderStatus.AWAITING_PAYMENT,
                        OrderStatus.CONFIRMING, OrderStatus.CONFIRMED);
        assertThatThrownBy(() -> checkout.cancel(account, id)).isInstanceOfSatisfying(OrderException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void cancelWinsAgainstInFlightCaptureAndReconcilesRefund() {
        var id = checkout.checkout(account, request).orderId();
        var stale = claimDue(id);
        doAnswer(call -> moveHold(Status.RELEASED)).when(inventory).release(any());
        assertThat(checkout.cancel(account, id).status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(transitions.decide(stale, PaymentDecision.CONFIRM)).isEmpty();
        var state = captured(id, BigDecimal.valueOf(19));
        var attemptId = state.acceptedAttemptId().orElseThrow();
        var refundId = UUID.randomUUID();
        doReturn(new RefundResult(refundId, attemptId, RefundReason.ORDER_REQUEST, false))
                .when(payments).requestRefund(id, "reverse:" + id);
        wake(id);
        verify(payments).requestRefund(id, "reverse:" + id);
        assertThat(checkout.history(account, id).refundStatus()).isEqualTo(RefundStatus.PENDING);
        var completed = new RefundResult(refundId, attemptId, RefundReason.ORDER_REQUEST, true);
        doReturn(Optional.of(new PaymentState(state.paymentId(), state.terms(), state.acceptedAttemptId(),
                state.attempts(), List.of(completed)))).when(payments).findByOrderId(id);
        wake(id);
        assertThat(checkout.history(account, id).refundStatus()).isEqualTo(RefundStatus.REFUNDED);
        assertThat(checkout.cancel(account, id).status()).isEqualTo(OrderStatus.CANCELLED);
        verify(inventory, times(1)).release(any());
        verify(inventory, never()).confirm(any());
        verify(payments, times(1)).requestRefund(id, "reverse:" + id);
    }

    @Test
    void confirmationIntentSurvivesLostInventoryResponseAndBlocksCancellation() {
        var id = checkout.checkout(account, request).orderId();
        captured(id, BigDecimal.valueOf(19));
        doAnswer(call -> {
            moveHold(Status.CONFIRMED);
            throw new IllegalStateException("Confirmation response lost");
        }).when(inventory).confirm(any());
        assertThatThrownBy(() -> wake(id))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Confirmation response lost");
        assertThat(checkout.get(account, id).status()).isEqualTo(OrderStatus.CONFIRMING);
        assertThatThrownBy(() -> checkout.cancel(account, id)).isInstanceOf(OrderException.class);
        wake(id);
        assertThat(checkout.get(account, id).status()).isEqualTo(OrderStatus.CONFIRMED);
        verify(inventory, times(1)).confirm(any());
        verify(carts).completePurchasedCart(customer, request.cartId(), 3L);
    }

    @Test
    void mismatchedCaptureReleasesStockAndRequestsFullRefund() {
        var id = checkout.checkout(account, request).orderId();
        var state = captured(id, BigDecimal.ONE);
        doAnswer(call -> moveHold(Status.RELEASED)).when(inventory).release(any());
        stubRefund(id, state);
        wake(id);
        assertThat(checkout.get(account, id).status()).isEqualTo(OrderStatus.CANCELLED);
        verify(inventory, never()).confirm(any());
        verify(payments).requestRefund(id, "reverse:" + id);
    }

    @Test
    void expiredBatchPreventsConfirmationEvenWithAcceptedCapture() {
        var id = checkout.checkout(account, request).orderId();
        var state = captured(id, BigDecimal.valueOf(19));
        stubRefund(id, state);
        moveHold(Status.EXPIRED);
        wake(id);
        assertThat(checkout.get(account, id).status()).isEqualTo(OrderStatus.EXPIRED);
        verify(inventory, never()).confirm(any());
        verify(payments).requestRefund(id, "reverse:" + id);
    }

    @Test
    void paymentUsesOwnedOrderTermsAndRejectsForeignAndCancelledOrders() {
        var id = checkout.checkout(account, request).orderId();
        var foreign = UUID.randomUUID();
        doReturn(Optional.of(UUID.randomUUID())).when(identities).findActiveCustomerIdByAccountId(foreign);
        var attempt = new Attempt(UUID.randomUUID(), UUID.randomUUID(), AttemptStatus.PENDING);
        var expected = new PaymentInitiationApi.Started(attempt, "MOCK", "test");
        var terms = new PaymentTerms(new BigDecimal("19.00"), "INR", deadline);
        doReturn(expected).when(initiation).initiate(id, terms, "test-key");
        assertThatThrownBy(() -> orderPayments.start(foreign, id, "test-key"))
                .isInstanceOfSatisfying(OrderException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> orderPayments.status(foreign, id)).isInstanceOf(OrderException.class);
        assertThatThrownBy(() -> orderPayments.simulate(foreign, id, attempt.attemptId(),
                MockPaymentApi.Scenario.SUCCESS, null)).isInstanceOf(OrderException.class);
        assertThat(orderPayments.start(account, id, "test-key")).isEqualTo(expected);
        doAnswer(call -> moveHold(Status.RELEASED)).when(inventory).release(any());
        checkout.cancel(account, id);
        assertThatThrownBy(() -> orderPayments.start(account, id, "test-key"))
                .isInstanceOfSatisfying(OrderException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(initiation, times(1)).initiate(id, terms, "test-key");
    }

    @Test
    void foreignCustomerCannotCancelOrReadHistory() {
        var id = checkout.checkout(account, request).orderId();
        var other = UUID.randomUUID();
        doReturn(Optional.of(UUID.randomUUID())).when(identities).findActiveCustomerIdByAccountId(other);
        assertThatThrownBy(() -> checkout.cancel(other, id)).isInstanceOfSatisfying(OrderException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> checkout.history(other, id)).isInstanceOfSatisfying(OrderException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(inventory, never()).release(any());
    }

    @Test
    void orderGrantsOnlyOneMatchingPickClaimAfterConfirmation() {
        var id = checkout.checkout(account, request).orderId();
        var stranger = UUID.randomUUID();
        doReturn(Optional.of(UUID.randomUUID())).when(identities).findActiveCustomerIdByAccountId(stranger);
        assertThat(deliveryOrders.owns(account, id)).isTrue();
        assertThat(deliveryOrders.owns(stranger, id)).isFalse();
        assertThat(deliveryOrders.destination(id, store)).isEmpty();
        var reservation = hold.get().id();
        var task = UUID.randomUUID();
        var picker = UUID.randomUUID();
        assertThat(picks.confirmed(id)).isEmpty();
        assertThat(picks.claimPick(id, store, reservation, task, picker)).isEqualTo(ClaimResult.REJECTED);
        captured(id, BigDecimal.valueOf(19));
        doAnswer(call -> moveHold(Status.CONFIRMED)).when(inventory).confirm(any());
        wake(id);
        var source = picks.confirmed(id).orElseThrow();
        assertThat(source.reservationId()).isEqualTo(reservation);
        assertThat(picks.claimPick(id, store, UUID.randomUUID(), task, picker)).isEqualTo(ClaimResult.REJECTED);
        assertThat(picks.claimPick(id, UUID.randomUUID(), reservation, task, picker)).isEqualTo(ClaimResult.REJECTED);
        assertThat(picks.claimPick(id, store, reservation, task, picker)).isEqualTo(ClaimResult.GRANTED);
        assertThat(picks.claimPick(id, store, reservation, task, picker)).isEqualTo(ClaimResult.GRANTED);
        assertThat(deliveryOrders.destination(id, store).orElseThrow().addressLine1()).isEqualTo("1 Street");
        assertThat(deliveryOrders.destination(id, UUID.randomUUID())).isEmpty();
        assertThat(picks.claimPick(id, store, reservation, task, UUID.randomUUID())).isEqualTo(ClaimResult.REJECTED);
        assertThat(picks.claimPick(id, store, reservation, UUID.randomUUID(), picker)).isEqualTo(ClaimResult.REJECTED);
    }

    @Test
    void freeCheckoutConfirmsWithoutPaidCapture() {
        doReturn(quote(BigDecimal.ZERO)).when(carts).evaluateCheckout(customer);
        doAnswer(call -> new Attempt(UUID.randomUUID(), UUID.randomUUID(), AttemptStatus.NO_PAYMENT_REQUIRED))
                .when(payments).startPayment(any(), any(), any(), any(), any());
        doAnswer(call -> moveHold(Status.CONFIRMED)).when(inventory).confirm(any());
        assertThat(checkout.checkout(account, request).status()).isEqualTo(OrderStatus.CONFIRMED);
        verify(inventory).confirm(any());
    }

    private ReservationResult moveHold(Status status) {
        var previous = hold.get();
        var result = new ReservationResult(previous.id(), previous.orderId(), store, status, deadline);
        hold.set(result);
        return result;
    }

    private PaymentState captured(UUID id, BigDecimal amount) {
        var attempt = new Attempt(UUID.randomUUID(), UUID.randomUUID(), AttemptStatus.CAPTURED);
        var state = new PaymentState(attempt.paymentId(), new PaymentTerms(amount, "INR", deadline),
                Optional.of(attempt.attemptId()), List.of(attempt), List.of());
        doReturn(Optional.of(state)).when(payments).findByOrderId(id);
        return state;
    }

    private void stubRefund(UUID id, PaymentState state) {
        doReturn(new RefundResult(UUID.randomUUID(), state.acceptedAttemptId().orElseThrow(),
                RefundReason.ORDER_REQUEST, false)).when(payments).requestRefund(id, "reverse:" + id);
    }

    private OrderWork claimDue(UUID id) {
        // Keep the row locked until the claim commits so other recovery workers cannot take it.
        return new TransactionTemplate(transactionManager).execute(status -> {
            int updated = db.update("""
                    UPDATE "order".customer_order
                    SET reconcile_at = TIMESTAMPTZ '2000-01-01 00:00:00+00'
                    WHERE id = :id
                    """, Map.of("id", id));
            assertThat(updated).isEqualTo(1);
            return transitions.claim(id).orElseThrow(() -> new AssertionError("Missing workflow claim for " + id));
        });
    }

    private void wake(UUID id) {
        var work = claimDue(id);
        lifecycle.reconcileClaimed(work);
    }

    private CartCheckout quote() {
        return quote(BigDecimal.valueOf(19));
    }

    private CartCheckout quote(BigDecimal net) {
        var delivery = CartAddressSnapshot.builder().id(address).recipientName("Recipient")
                .recipientPhone("9000000000").addressLine1("1 Street").city("Mumbai").state("MH")
                .postalCode("400001").countryCode("IN").build();
        var item = CartCheckoutLine.builder().skuId(sku).skuName("Milk 1L").productName("Milk")
                .packQuantity(BigDecimal.ONE).unitOfMeasure("L").quantity(2).currency("INR")
                .basePrice(BigDecimal.TEN).baseAmount(BigDecimal.valueOf(20)).discount(BigDecimal.valueOf(20).subtract(net))
                .netAmount(net).priceId(UUID.randomUUID()).priceRevision(1L).valid(true).build();
        return CartCheckout.builder().cartId(request.cartId()).revision(3L).fingerprint(request.fingerprint())
                .addressId(address).address(delivery).storeId(store).currency("INR").lines(List.of(item))
                .subtotal(item.baseAmount()).discountTotal(item.discount()).total(item.netAmount())
                .deliveryFee(BigDecimal.ZERO).handlingFee(BigDecimal.ZERO).quoteTime(Instant.now()).valid(true).build();
    }
}
