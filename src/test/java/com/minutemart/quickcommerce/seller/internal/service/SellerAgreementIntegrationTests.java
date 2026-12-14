package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.seller.internal.dto.AgreementResponse;
import com.minutemart.quickcommerce.seller.internal.dto.AgreementTerms;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.enums.OwnershipTransferPoint;
import com.minutemart.quickcommerce.seller.internal.enums.PaymentDueBasis;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.AgreementPdfWorkRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAgreementRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "storage.backend=local", "storage.local-root=./target/test-storage", "storage.cleanup-delay=PT24H",
        "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test"
})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SellerAgreementIntegrationTests {
    private static final String PATH = "/api/v1/seller/agreements";
    private static final String ADMIN = "/api/v1/admin/sellers/{sellerId}/agreements";

    @Autowired private MockMvc mvc;
    @Autowired private SellerRegistrationService registrations;
    @Autowired private SellerAgreementService service;
    @Autowired private AgreementPdfStorage pdfs;
    @Autowired private AgreementPdfReconciler reconciler;
    @Autowired private AgreementPdfWorkRepository work;
    @Autowired private SellerAgreementRepository agreements;
    @Autowired private SellerRepository sellers;
    @Autowired private StorageApi storage;

    private final UUID admin = UUID.randomUUID();
    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final LocalDate today = SellerAgreement.businessDate(Instant.now());
    private UUID sellerId;
    private byte[] pdf;

    @BeforeEach
    void register() throws Exception {
        var details = SellerBusinessDetails.builder().legalName("Supplier").displayName("Supplier")
                .sellerType(SellerType.DISTRIBUTOR).build();
        sellerId = registrations.register(owner, details).id();
        registrations.register(other, details);
        try (var document = new PDDocument(); var out = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.save(out);
            pdf = out.toByteArray();
        }
    }

    @AfterEach
    void cleanup() {
        if (sellerId != null) {
            for (var agreement : agreements.findBySellerIdOrderByCreatedAtDesc(sellerId)) {
                var tasks = work.findByAgreementId(agreement.getId());
                for (var task : tasks) {
                    storage.delete(AgreementPdfTransactions.reference(agreement.getId(), task.getStorageObjectId()));
                }
                work.deleteAll(tasks);
                if (agreement.getStorageObjectId() != null) {
                    storage.delete(AgreementPdfTransactions.reference(agreement.getId(), agreement.getStorageObjectId()));
                }
                agreements.delete(agreement);
            }
        }
        sellers.findByOwnerAccountId(owner).ifPresent(sellers::delete);
        sellers.findByOwnerAccountId(other).ifPresent(sellers::delete);
    }

    @Test
    void onlyTheOwnerCanReadAndAcceptSentTermsAndDraftsAreHidden() throws Exception {
        var applicant = jwt().jwt(token -> token.subject(owner.toString()));
        var outsider = jwt().jwt(token -> token.subject(other.toString()));
        var operator = jwt().jwt(token -> token.subject(admin.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        var draft = draftWithPdf();
        var id = draft.id();
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(ADMIN, sellerId).with(applicant)).andExpect(status().isForbidden());
        mvc.perform(get(ADMIN, sellerId).with(operator)).andExpect(status().isOk());
        mvc.perform(get(PATH).with(applicant)).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(PATH + "/{id}/document", id).with(applicant)).andExpect(status().isNotFound());
        assertThatThrownBy(() -> service.send(sellerId, id, owner, draft.version())).isInstanceOf(SellerException.class);
        var sent = service.send(sellerId, id, admin, draft.version());
        mvc.perform(get(PATH + "/{id}/document", id).with(outsider)).andExpect(status().isNotFound());
        mvc.perform(get(PATH + "/{id}/document", id).with(applicant)).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/pdf"));
        mvc.perform(patch(PATH + "/{id}/accept?version={v}", id, sent.version()).with(outsider))
                .andExpect(status().isNotFound());
        mvc.perform(patch(PATH + "/{id}/accept?version={v}", id, sent.version()).with(applicant))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.acceptedBy").value(owner.toString()));
        var current = service.requireActive(sellerId);
        service.terminate(sellerId, id, admin, current.version(), "Mutual termination");
        assertThatThrownBy(() -> service.requireActive(sellerId)).isInstanceOf(SellerException.class);
        assertThat(service.ownerGet(owner, id).acceptedAt()).isNotNull();
    }

    @Test
    void revisedTermsRequireNewPdfAndRetiredFilesAreCleanedUp() throws Exception {
        var draft = draftWithPdf();
        var id = draft.id();
        var old = agreements.findById(id).orElseThrow().getStorageObjectId();
        var revised = service.revise(sellerId, id, admin, draft.version(), terms(today, today.plusDays(90)));
        assertThat(revised.hasDocument()).isFalse();
        assertThatThrownBy(() -> service.send(sellerId, id, admin, revised.version())).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> pdfs.upload(sellerId, id, admin, draft.version(), new ByteArrayInputStream(pdf)))
                .isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> pdfs.upload(sellerId, id, admin, revised.version(), new ByteArrayInputStream(new byte[5])))
                .isInstanceOf(SellerException.class);
        reconciler.reconcile();
        assertThat(work.findByAgreementId(id)).isEmpty();
        assertThat(storage.find(AgreementPdfTransactions.reference(id, old))
                .filter(file -> file.status() == StorageObjectStatus.READY)).isEmpty();
    }

    @Test
    void concurrentAcceptanceSerializesOverlappingAgreementsForTheSameSeller() throws Exception {
        var a = draftWithPdf();
        var b = draftWithPdf();
        var first = service.send(sellerId, a.id(), admin, a.version());
        var second = service.send(sellerId, b.id(), admin, b.version());
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var one = pool.submit(() -> accept(start, first));
            var two = pool.submit(() -> accept(start, second));
            start.countDown();
            assertThat(one.get(15, TimeUnit.SECONDS)).isNotEqualTo(two.get(15, TimeUnit.SECONDS));
        }
        assertThat(service.requireActive(sellerId).id()).isIn(first.id(), second.id());
    }

    private boolean accept(CountDownLatch start, AgreementResponse sent) throws InterruptedException {
        start.await();
        try {
            service.accept(owner, sent.id(), sent.version());
            return true;
        } catch (SellerException ex) {
            assertThat(ex.getStatus().value()).isEqualTo(409);
            return false;
        }
    }

    private AgreementResponse draftWithPdf() throws Exception {
        var draft = service.create(sellerId, admin, terms(today, today.plusDays(30)));
        return pdfs.upload(sellerId, draft.id(), admin, draft.version(), new ByteArrayInputStream(pdf));
    }

    private AgreementTerms terms(LocalDate from, LocalDate until) {
        return AgreementTerms.builder().paymentCycleDays(15).paymentDueBasis(PaymentDueBasis.GOODS_ACCEPTANCE)
                .ownershipTransferPoint(OwnershipTransferPoint.GOODS_ACCEPTANCE)
                .effectiveFrom(from).effectiveUntil(until).build();
    }
}
