package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.seller.internal.dto.BankAccountDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.dto.VerifyBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.enums.BankAccountType;
import com.minutemart.quickcommerce.seller.internal.enums.BankVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerBankAccountRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "storage.backend=local", "storage.local-root=./target/test-storage", "storage.cleanup-delay=PT24H",
        "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test"
})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SellerDocumentIntegrationTests {
    private static final String PATH = "/api/v1/seller/documents";
    private static final String ADMIN = "/api/v1/admin/sellers/{sellerId}/documents";

    @Autowired private MockMvc mvc;
    @Autowired private SellerRegistrationService registrations;
    @Autowired private SellerBankAccountService banks;
    @Autowired private SellerBankAccountRepository bankAccounts;
    @Autowired private SellerDocumentStorage uploads;
    @Autowired private SellerDocumentService service;
    @Autowired private SellerDocumentRepository documents;
    @Autowired private SellerRepository sellers;
    @Autowired private SellerDocumentReconciler reconciler;
    @Autowired private SellerDocumentTransactions transactions;
    @Autowired private StorageApi storage;

    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();
    private UUID sellerId;
    private byte[] png;

    @BeforeEach
    void setUp() throws Exception {
        var business = SellerBusinessDetails.builder().legalName("Test Supplier").displayName("Test")
                .sellerType(SellerType.DISTRIBUTOR).build();
        sellerId = registrations.register(owner, business).id();
        registrations.register(other, business);
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", output);
        png = output.toByteArray();
    }

    @AfterEach
    void cleanUp() {
        if (sellerId != null) {
            bankAccounts.findBySellerId(sellerId).ifPresent(bankAccounts::delete);
            for (var state : DocumentState.values()) {
                var rows = documents.findBySellerIdAndStateOrderByDocumentType(sellerId, state);
                for (var row : rows) {
                    storage.delete(new StoredObjectReference(row.getStorageObjectId(), "seller",
                            row.getDocumentType().name(), sellerId));
                }
                documents.deleteAll(rows);
            }
        }
        sellers.findByOwnerAccountId(owner).ifPresent(sellers::delete);
        sellers.findByOwnerAccountId(other).ifPresent(sellers::delete);
    }

    @Test
    void uploadIgnoresClientMimeAndOnlyOwnerOrAdminCanDownload() throws Exception {
        var applicant = jwt().jwt(token -> token.subject(owner.toString()));
        var reviewer = jwt().jwt(token -> token.subject(admin.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(multipart(HttpMethod.PUT, PATH + "/PAN_CARD")
                        .file(new MockMultipartFile("file", "fake.pdf", "application/pdf", png))
                        .file(new MockMultipartFile("metadata", "", "application/json",
                                """
                                {"idempotencyKey":"pan-upload","documentNumber":"ABCDE1234F"}
                                """.getBytes(StandardCharsets.UTF_8))).with(applicant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.documentNumber").value("****234F"))
                .andExpect(jsonPath("$.data.storageObjectId").doesNotExist());
        var id = service.list(sellerId).getFirst().id();
        mvc.perform(get(PATH + "/{id}/content", id).with(applicant))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("private")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
        mvc.perform(get(PATH + "/{id}/content", id).with(jwt().jwt(t -> t.subject(other.toString()))))
                .andExpect(status().isNotFound());
        mvc.perform(get(ADMIN, sellerId).with(applicant)).andExpect(status().isForbidden());
        mvc.perform(patch(ADMIN + "/{id}/verify", sellerId, id).with(applicant)).andExpect(status().isForbidden());
        mvc.perform(get(ADMIN + "/{id}/content", sellerId, id).with(reviewer)).andExpect(status().isOk());
        mvc.perform(patch(ADMIN + "/{id}/reject", sellerId, id).with(reviewer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(ADMIN + "/{id}/reject", sellerId, id).with(reviewer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Unreadable\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.verificationStatus").value("REJECTED"));
    }

    @Test
    void replacementResetsVerificationAndRetiredDocumentsCannotBeReplayedOrDownloaded() throws Exception {
        var first = upload("first");
        assertThat(upload("first")).isEqualTo(first);
        assertThatThrownBy(() -> service.verify(sellerId, first, owner)).isInstanceOf(SellerException.class);
        service.verify(sellerId, first, admin);
        var oldDownload = uploads.download(sellerId, first);
        var second = upload("second");
        assertThat(second).isNotEqualTo(first);
        assertThat(service.get(sellerId, second).verificationStatus()).isEqualTo(DocumentVerificationStatus.PENDING);
        assertThatThrownBy(() -> oldDownload.source().getInputStream()).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> upload("first")).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> service.delete(other, second)).isInstanceOf(SellerException.class);
        service.delete(owner, second);
        assertThat(service.list(sellerId)).isEmpty();
        reconciler.reconcile();
        assertThat(documents.findById(first).orElseThrow().getState()).isEqualTo(DocumentState.DELETED);
        assertThat(documents.findById(second).orElseThrow().getState()).isEqualTo(DocumentState.DELETED);
    }

    @Test
    void interruptedReplacementKeepsOldDocumentUntilRecoveryAndDeleteCancelsLaterReplacement() throws Exception {
        var first = upload("initial");
        var replacement = stageReady("replacement");
        assertThat(service.list(sellerId).getFirst().id()).isEqualTo(first);
        assertThatThrownBy(() -> service.verify(sellerId, first, admin)).isInstanceOf(SellerException.class);
        reconciler.reconcile();
        assertThat(service.list(sellerId).getFirst().id()).isEqualTo(replacement);
        stageReady("cancelled");
        service.delete(owner, replacement);
        reconciler.reconcile();
        assertThat(service.list(sellerId)).isEmpty();
    }

    private UUID stageReady(String key) throws Exception {
        var type = SellerDocumentType.ADDRESS_PROOF;
        var upload = new SellerDocumentUpload(key, null, null);
        var file = KycFile.read(new ByteArrayInputStream(png));
        var fingerprint = file.fingerprint(upload);
        var command = StoreObjectCommand.builder()
                .ownerModule("seller").ownerType(type.name()).ownerId(sellerId)
                .contentType(file.contentType()).idempotencyKey(key).requestFingerprint(fingerprint).build();
        return storage.store(command, new ByteArrayInputStream(file.bytes()), snapshot ->
                transactions.stage(owner, sellerId, type, upload, snapshot.id(), fingerprint));
    }

    @Test
    void bankReviewIsBoundToTheExactVerifiedChequeAndResetsOnRetirement() throws Exception {
        var account = banks.create(owner,
                new BankAccountDetails("Test Supplier", "001234567890", BankAccountType.CURRENT, "HDFC0001234"));
        var cheque = uploadCheque("original");
        var request = new VerifyBankAccountRequest(account.id(), account.version(), cheque, "001234567890");
        assertThatThrownBy(() -> banks.verify(sellerId, admin, request)).isInstanceOf(SellerException.class);
        service.verify(sellerId, cheque, admin);
        var wrong = new VerifyBankAccountRequest(account.id(), account.version(), cheque, "991234567890");
        assertThatThrownBy(() -> banks.verify(sellerId, admin, wrong)).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> banks.verify(sellerId, owner, request)).isInstanceOf(SellerException.class);
        var verified = banks.verify(sellerId, admin, request);
        assertThat(verified.verifiedDocumentId()).isEqualTo(cheque);
        banks.requireVerifiedForApproval(sellerId);

        var replacement = uploadCheque("replacement");
        var pending = banks.current(owner);
        assertThat(pending.verificationStatus()).isEqualTo(BankVerificationStatus.PENDING);
        assertThat(pending.verifiedDocumentId()).isNull();
        assertThatThrownBy(() -> banks.requireVerifiedForApproval(sellerId)).isInstanceOf(SellerException.class);
        service.verify(sellerId, replacement, admin);
        var stale = new VerifyBankAccountRequest(account.id(), pending.version(), cheque, "001234567890");
        assertThatThrownBy(() -> banks.verify(sellerId, admin, stale)).isInstanceOf(SellerException.class);
        banks.verify(sellerId, admin,
                new VerifyBankAccountRequest(account.id(), pending.version(), replacement, "001234567890"));
        service.delete(owner, replacement);
        assertThat(banks.current(owner).verificationStatus()).isEqualTo(BankVerificationStatus.PENDING);
        assertThatThrownBy(() -> banks.requireVerifiedForApproval(sellerId)).isInstanceOf(SellerException.class);
    }

    private UUID uploadCheque(String key) throws Exception {
        return uploads.upload(owner, SellerDocumentType.CANCELLED_CHEQUE,
                new SellerDocumentUpload(key, null, null), new ByteArrayInputStream(png)).id();
    }

    @Test
    void concurrentReviewsCannotOverwriteEachOther() throws Exception {
        var id = upload("proof");
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var verify = pool.submit(() -> review(start, () -> service.verify(sellerId, id, admin)));
            var reject = pool.submit(() -> review(start, () -> service.reject(sellerId, id, admin, "Unreadable")));
            start.countDown();
            assertThat(verify.get(15, TimeUnit.SECONDS)).isNotEqualTo(reject.get(15, TimeUnit.SECONDS));
        }
    }

    private boolean review(CountDownLatch start, Runnable operation) throws InterruptedException {
        start.await();
        try {
            operation.run();
            return true;
        } catch (SellerException conflict) {
            assertThat(conflict.getStatus().value()).isEqualTo(409);
            return false;
        }
    }

    private UUID upload(String key) throws Exception {
        return uploads.upload(owner, SellerDocumentType.ADDRESS_PROOF,
                new SellerDocumentUpload(key, null, null), new ByteArrayInputStream(png)).id();
    }
}
