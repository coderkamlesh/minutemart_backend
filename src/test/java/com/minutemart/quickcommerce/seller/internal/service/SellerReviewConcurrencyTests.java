package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerClassification;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test")
@ActiveProfiles("dev")
class SellerReviewConcurrencyTests {
    @Autowired private SellerRegistrationService registrations;
    @Autowired private SellerApprovalService approvals;
    @Autowired private SellerRepository sellers;
    private final UUID owner = UUID.randomUUID();

    @AfterEach
    void cleanup() {
        sellers.findByOwnerAccountId(owner).ifPresent(sellers::delete);
    }

    @Test
    void conflictingClassificationsCannotBothCommitFromTheSameReviewVersion() throws Exception {
        var draft = registrations.register(owner, SellerBusinessDetails.builder()
                .legalName("Supplier").displayName("Supplier").sellerType(SellerType.DISTRIBUTOR).build());
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> classify(start, draft.id(), draft.version(), true));
            var second = pool.submit(() -> classify(start, draft.id(), draft.version(), false));
            start.countDown();
            assertThat(first.get(15, TimeUnit.SECONDS)).isNotEqualTo(second.get(15, TimeUnit.SECONDS));
        }
        assertThat(registrations.current(owner).version()).isEqualTo(draft.version() + 1);
    }

    private boolean classify(CountDownLatch start, UUID sellerId, long version, boolean food) throws InterruptedException {
        start.await();
        try {
            approvals.classify(sellerId, UUID.randomUUID(), version, new SellerClassification(food, false));
            return true;
        } catch (SellerException ex) {
            assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_VERSION_CONFLICT);
            return false;
        }
    }
}
