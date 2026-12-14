package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.seller.events.SellerApprovedEvent;
import com.minutemart.quickcommerce.seller.internal.dto.AgreementTerms;
import com.minutemart.quickcommerce.seller.internal.dto.BankAccountDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerClassification;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.dto.SellerRegistrationResponse;
import com.minutemart.quickcommerce.seller.internal.dto.VerifyBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.BankAccountType;
import com.minutemart.quickcommerce.seller.internal.enums.OwnershipTransferPoint;
import com.minutemart.quickcommerce.seller.internal.enums.PaymentDueBasis;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAgreementRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test")
@ActiveProfiles("dev")
@AutoConfigureMockMvc
@RecordApplicationEvents
@Transactional
class SellerApprovalIntegrationTests {
    private static final String ADMIN = "/api/v1/admin/sellers";
    private static final String OWNER = "/api/v1/seller/registration";

    @Autowired private MockMvc mvc;
    @Autowired private SellerRepository sellers;
    @Autowired private SellerAddressService addresses;
    @Autowired private SellerDocumentRepository documents;
    @Autowired private SellerDocumentService kyc;
    @Autowired private SellerAgreementRepository agreements;
    @Autowired private SellerAgreementService agreementService;
    @Autowired private SellerBankAccountService banks;
    @Autowired private SellerApprovalService approvals;
    @Autowired private SellerReviewQuery reviews;
    @Autowired private SellerTradingService trading;

    private final UUID owner = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();
    private final Instant now = Instant.now();
    private Seller seller;

    @BeforeEach
    void draft() {
        var business = SellerBusinessDetails.builder().legalName("Supplier").displayName("Supplier")
                .sellerType(SellerType.DISTRIBUTOR).build();
        seller = sellers.saveAndFlush(new Seller(owner, business, now));
    }

    @Test
    void onlyAdministratorsMayClassifyAndTheOwnerCannotSelfReview() throws Exception {
        var applicant = jwt().jwt(t -> t.subject(owner.toString()));
        var operator = jwt().jwt(t -> t.subject(admin.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mvc.perform(get(OWNER + "/checklist")).andExpect(status().isUnauthorized());
        mvc.perform(get(OWNER + "/checklist").with(applicant))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.canSubmit").value(false));
        mvc.perform(get(ADMIN).with(applicant)).andExpect(status().isForbidden());
        mvc.perform(patch(ADMIN + "/{id}/approve?version=0", seller.getId()).with(applicant))
                .andExpect(status().isForbidden());
        mvc.perform(get(ADMIN + "?status=DRAFT&sellerType=DISTRIBUTOR&size=1").with(operator))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.sellers[0].status").value("DRAFT"));
        mvc.perform(patch(ADMIN + "/{id}/classification?version=0", seller.getId())
                        .with(applicant.authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"foodSupplier":false,"businessRegistrationRequired":false}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void submissionAllowsPendingChecksButUnclassifiedApplicationsCannotBeApproved() {
        var submitted = submit();
        var progress = reviews.ownerChecklist(owner);
        assertThat(progress.pendingDocuments()).contains(SellerDocumentType.CANCELLED_CHEQUE);
        assertThat(progress.canApprove()).isFalse();
        assertThatThrownBy(() -> approvals.approve(submitted.id(), admin, submitted.version()))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_CLASSIFICATION_REQUIRED));
    }

    @Test
    void rejectionReopenAndResubmissionPreserveReasonAndRequireAdditionalDocuments() {
        var submitted = submit();
        var classified = approvals.classify(seller.getId(), admin, submitted.version(), new SellerClassification(true, true));
        var rejected = approvals.reject(seller.getId(), admin, classified.version(), "Missing licence");
        var draft = approvals.reopen(owner, rejected.version());
        assertThat(draft.status()).isEqualTo(SellerStatus.DRAFT);
        assertThat(reviews.ownerChecklist(owner).missingOrInvalidDocuments())
                .containsExactlyInAnyOrder(SellerDocumentType.FSSAI_LICENSE, SellerDocumentType.BUSINESS_REGISTRATION);
        var history = reviews.history(seller.getId());
        assertThat(history).hasSize(3);
        assertThat(history.get(1).reason()).isEqualTo("Missing licence");
        assertThat(history.get(1).changedBy()).isEqualTo(admin);
        assertThat(reviews.ownerHistory(owner).get(1).changedBy()).isNull();
        assertThatThrownBy(() -> approvals.submit(owner, draft.version())).isInstanceOf(SellerException.class);
    }

    @Test
    void rejectionDeniesTradingEvenWithASellerClaim() {
        var submitted = submit();
        approvals.reject(submitted.id(), admin, submitted.version(), "Incorrect business details");
        assertThatThrownBy(() -> trading.requireTradingOwner(token(List.of("SELLER"))))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_TRADING_DISABLED));
    }

    @Test
    void terminatedAgreementBlocksNewPurchasesWithoutChangingSellerStatus() {
        var approved = approve();
        var active = agreementService.requireActive(approved.id());
        agreementService.terminate(approved.id(), active.id(), admin, active.version(), "Contract ended");
        assertThat(reviews.checklist(approved.id()).tradingEligible()).isFalse();
        assertThatThrownBy(() -> trading.requireEligible(approved.id())).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.AGREEMENT_REQUIRED));
    }

    @Test
    void suspensionBlocksEvenAnExistingSellerToken(ApplicationEvents events) {
        var approved = approve();
        assertThat(events.stream(SellerApprovedEvent.class).map(SellerApprovedEvent::ownerAccountId).toList())
                .containsExactly(owner);
        var token = token(List.of("SELLER"));
        assertThat(trading.requireTradingOwner(token)).isEqualTo(approved.id());
        approvals.suspend(approved.id(), admin, approved.version(), "Review required");
        assertThat(reviews.ownerChecklist(owner).tradingEligible()).isFalse();
        assertThatThrownBy(() -> trading.requireTradingOwner(token)).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_TRADING_DISABLED));
    }

    @Test
    void reactivationChecksAgreementAgainAndDoesNotEraseEarlierDecisions() {
        var approved = approve();
        var first = approvals.suspend(approved.id(), admin, approved.version(), "Review");
        var restored = approvals.reactivate(approved.id(), admin, first.version());
        assertThat(restored.status()).isEqualTo(SellerStatus.APPROVED);
        var second = approvals.suspend(approved.id(), admin, restored.version(), "Contract ended");
        var active = agreementService.requireActive(approved.id());
        agreementService.terminate(approved.id(), active.id(), admin, active.version(), "Contract ended");
        assertThat(reviews.history(approved.id())).hasSize(5);
        assertThatThrownBy(() -> approvals.reactivate(approved.id(), admin, second.version()))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.AGREEMENT_REQUIRED));
    }

    @Test
    void approvalDoesNotTurnAnApplicantTokenIntoATradingToken() {
        approve();
        assertThatThrownBy(() -> trading.requireTradingOwner(token(List.of()))).isInstanceOf(SellerException.class);
    }

    @Test
    void staleAdminCannotRejectAfterAnotherAdminClassifiedTheSeller() {
        var submitted = submit();
        approvals.classify(submitted.id(), admin, submitted.version(), new SellerClassification(false, false));
        assertThatThrownBy(() -> approvals.reject(submitted.id(), UUID.randomUUID(), submitted.version(), "Old review"))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_VERSION_CONFLICT));
    }

    private SellerRegistrationResponse submit() {
        addresses.create(owner, SellerAddressDetails.builder().addressType(SellerAddressType.REGISTERED)
                .addressLine1("1 Test Street").city("Mumbai").state("Maharashtra").postalCode("400001").build());
        document(SellerDocumentType.PAN_CARD, "ABCDE1234F");
        document(SellerDocumentType.ADDRESS_PROOF, null);
        document(SellerDocumentType.CANCELLED_CHEQUE, null);
        banks.create(owner, new BankAccountDetails("Supplier", "001234567890", BankAccountType.CURRENT, "HDFC0001234"));
        return approvals.submit(owner, seller.getVersion());
    }

    private SellerRegistrationResponse approve() {
        var submitted = submit();
        UUID id = submitted.id();
        var classified = approvals.classify(id, admin, submitted.version(), new SellerClassification(false, false));
        for (var doc : kyc.list(id)) {
            kyc.verify(id, doc.id(), admin);
            if (doc.documentType() == SellerDocumentType.CANCELLED_CHEQUE) {
                var bank = banks.current(owner);
                banks.verify(id, admin, new VerifyBankAccountRequest(bank.id(), bank.version(), doc.id(), "001234567890"));
            }
        }
        var today = SellerAgreement.businessDate(now);
        var terms = AgreementTerms.builder().paymentCycleDays(15).paymentDueBasis(PaymentDueBasis.GOODS_ACCEPTANCE)
                .ownershipTransferPoint(OwnershipTransferPoint.GOODS_ACCEPTANCE)
                .effectiveFrom(today).effectiveUntil(today.plusDays(30)).build();
        var agreement = new SellerAgreement(id, admin, terms, now);
        agreement.attach(UUID.randomUUID(), now);
        agreement.send(now);
        agreement.accept(owner, now);
        agreements.saveAndFlush(agreement);
        assertThat(reviews.checklist(id).canApprove()).isTrue();
        return approvals.approve(id, admin, classified.version());
    }

    private void document(SellerDocumentType type, String number) {
        var document = new SellerDocument(seller.getId(), type, new SellerDocumentUpload(type.name(), number, null),
                UUID.randomUUID(), "a".repeat(64), now);
        document.activate(now);
        documents.saveAndFlush(document);
    }

    private Jwt token(List<String> roles) {
        return Jwt.withTokenValue("test").header("alg", "none").claim("sub", owner.toString()).claim("roles", roles).build();
    }
}
