package com.minutemart.quickcommerce.seller.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.seller.internal.dto.AgreementTerms;
import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import com.minutemart.quickcommerce.seller.internal.enums.OwnershipTransferPoint;
import com.minutemart.quickcommerce.seller.internal.enums.PaymentDueBasis;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SellerAgreementTest {
    private final Instant now = Instant.parse("2027-01-01T18:30:00Z");
    private final LocalDate start = LocalDate.of(2027, 1, 2);
    private final UUID admin = UUID.randomUUID();
    private final UUID owner = UUID.randomUUID();

    @Test
    void inclusiveDatesUseIndianMidnightAndTerminationPreservesAcceptance() {
        assertThat(SellerAgreement.businessDate(now.minusSeconds(1))).isEqualTo(start.minusDays(1));
        assertThat(SellerAgreement.businessDate(now)).isEqualTo(start);
        var agreement = new SellerAgreement(UUID.randomUUID(), admin, terms(start, start), now);
        assertThatThrownBy(() -> agreement.send(now)).isInstanceOf(SellerException.class);
        agreement.attach(UUID.randomUUID(), now);
        agreement.send(now);
        assertThat(agreement.active(start)).isFalse();
        agreement.accept(owner, now);
        assertThat(agreement.active(start.minusDays(1))).isFalse();
        assertThat(agreement.active(start)).isTrue();
        assertThat(agreement.active(start.plusDays(1))).isFalse();
        assertThatThrownBy(() -> agreement.attach(UUID.randomUUID(), now)).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> agreement.terminate(admin, " ", now)).isInstanceOf(SellerException.class);
        agreement.terminate(admin, "Mutual termination", now.plusSeconds(1));
        assertThat(agreement.active(start)).isFalse();
        assertThat(agreement.getAcceptedBy()).isEqualTo(owner);
        assertThat(agreement.getAcceptedAt()).isEqualTo(now);
        assertThat(agreement.getTerminatedBy()).isEqualTo(admin);
    }

    @Test
    void invalidPeriodsLateAcceptanceAndSecondDecisionsAreRejected() {
        assertThatThrownBy(() -> new SellerAgreement(UUID.randomUUID(), admin, terms(start, start.minusDays(1)), now))
                .isInstanceOf(SellerException.class);
        var agreement = new SellerAgreement(UUID.randomUUID(), admin, terms(start, start), now);
        agreement.attach(UUID.randomUUID(), now);
        agreement.send(now);
        assertThatThrownBy(() -> agreement.accept(owner, now.plusSeconds(86400))).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> agreement.reject(owner, " ", now)).isInstanceOf(SellerException.class);
        agreement.reject(owner, "Payment cycle too long", now);
        assertThat(agreement.getStatus()).isEqualTo(AgreementStatus.REJECTED);
        assertThatThrownBy(() -> agreement.accept(owner, now)).isInstanceOf(SellerException.class);
    }

    private AgreementTerms terms(LocalDate from, LocalDate until) {
        return AgreementTerms.builder().paymentCycleDays(15).paymentDueBasis(PaymentDueBasis.GOODS_ACCEPTANCE)
                .ownershipTransferPoint(OwnershipTransferPoint.GOODS_ACCEPTANCE)
                .effectiveFrom(from).effectiveUntil(until).build();
    }
}
