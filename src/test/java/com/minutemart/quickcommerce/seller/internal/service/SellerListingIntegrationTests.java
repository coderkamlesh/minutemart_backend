package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.seller.api.PreparePurchaseCommand;
import com.minutemart.quickcommerce.seller.api.SellerProcurementApi;
import com.minutemart.quickcommerce.seller.internal.dto.AgreementTerms;
import com.minutemart.quickcommerce.seller.internal.dto.BankAccountDetails;
import com.minutemart.quickcommerce.seller.internal.dto.CreateListingRequest;
import com.minutemart.quickcommerce.seller.internal.dto.ListingResponse;
import com.minutemart.quickcommerce.seller.internal.dto.ListingTerms;
import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAddress;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.entity.SellerBankAccount;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.BankAccountType;
import com.minutemart.quickcommerce.seller.internal.enums.ListingAction;
import com.minutemart.quickcommerce.seller.internal.enums.OwnershipTransferPoint;
import com.minutemart.quickcommerce.seller.internal.enums.PaymentDueBasis;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAddressRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAgreementRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerBankAccountRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test")
@ActiveProfiles("dev")
@AutoConfigureMockMvc
@Transactional
class SellerListingIntegrationTests {
    @TestConfiguration(proxyBeanMethods = false)
    static class CatalogFixture {
        @Bean
        @Primary
        CatalogSkuApi testCatalog() {
            return mock(CatalogSkuApi.class);
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private CatalogSkuApi catalog;
    @Autowired private SellerRepository sellers;
    @Autowired private SellerAddressRepository addresses;
    @Autowired private SellerDocumentRepository documents;
    @Autowired private SellerBankAccountRepository accounts;
    @Autowired private SellerAgreementRepository agreements;
    @Autowired private BankAccountCipher cipher;
    @Autowired private SellerListingService listings;
    @Autowired private SellerListingQuery query;
    @Autowired private SellerProcurementApi procurement;
    @Autowired private SellerApprovalService approvals;

    private final UUID admin = UUID.randomUUID();
    private final UUID owner = UUID.randomUUID();
    private final UUID sku = UUID.randomUUID();
    private final Instant now = Instant.now();
    private final BigDecimal price = new BigDecimal("40.25");
    private UUID sellerId;

    @BeforeEach
    void setup() {
        sellerId = supplier(owner);
        when(catalog.existsActiveSku(sku)).thenReturn(true);
        when(catalog.findSkusByIds(Set.of(sku))).thenReturn(Map.of(sku, snapshot(sku, SkuStatus.ACTIVE)));
    }

    @Test
    void sellerAndAdminOffersUseApprovedPricesAndHistoricalSnapshotsRemainUnchanged() {
        var initial = offer(sellerId, sku, price);
        var pending = listings.revisePrice(token(), initial.id(), initial.version(), new BigDecimal("44.00"));
        var secondSku = UUID.randomUUID();
        when(catalog.existsActiveSku(secondSku)).thenReturn(true);
        var draft = listings.create(token(), request(secondSku));
        var submitted = listings.submit(token(), draft.id(), draft.version());
        var second = listings.approve(sellerId, admin, draft.id(), submitted.version(), BigDecimal.TEN);
        when(catalog.findSkusByIds(Set.of(sku, secondSku)))
                .thenReturn(Map.of(sku, snapshot(sku, SkuStatus.ACTIVE), secondSku, snapshot(secondSku, SkuStatus.ACTIVE)));
        var purchase = procurement.preparePurchase(new PreparePurchaseCommand(sellerId,
                List.of(line(pending, 10), line(second, 15))));
        assertThat(purchase.subtotal()).isEqualByComparingTo("552.50");
        assertThat(purchase.items().getFirst().skuId()).isEqualTo(sku);
        assertThat(purchase.supplier().registeredAddress().city()).isEqualTo("Mumbai");
        assertThat(purchase.agreement().paymentCycleDays()).isEqualTo(15);
        var revised = listings.approve(sellerId, admin, pending.id(), pending.version(), new BigDecimal("42.00"));
        assertThat(revised.approvedSupplyPrice()).isEqualByComparingTo("42");
        assertThat(purchase.items().getFirst().unitSupplyPrice()).isEqualByComparingTo("40.25");
        assertThat(query.history(sellerId, pending.id(), 0, 10).items().getFirst().action())
                .isEqualTo(ListingAction.PRICE_APPROVED);
        assertThatThrownBy(() -> procurement.preparePurchase(new PreparePurchaseCommand(sellerId,
                List.of(line(pending, 10))))).isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.LISTING_CONFLICT));
    }

    @Test
    void supplierComparisonOrdersOffersByPriceAndExcludesSuspendedSellers() throws Exception {
        offer(sellerId, sku, price);
        UUID other = supplier(UUID.randomUUID());
        offer(other, sku, BigDecimal.TEN);
        var reviewer = jwt().jwt(t -> t.subject(admin.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        String path = "/api/v1/admin/catalog/skus/{skuId}/suppliers";
        mvc.perform(get(path, sku).with(reviewer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].sellerId").value(other.toString()))
                .andExpect(jsonPath("$.data.items[0].tradingEligible").value(true));
        approvals.suspend(other, admin, sellers.findById(other).orElseThrow().getVersion(), "Review");
        mvc.perform(get(path, sku).with(reviewer)).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].sellerId").value(sellerId.toString()));
    }

    @Test
    void sellerCannotReviewOrReadAnotherSuppliersOffer() throws Exception {
        var applicant = jwt().jwt(t -> t.subject(owner.toString()).claim("roles", List.of("SELLER")));
        var other = supplier(UUID.randomUUID());
        var listing = offer(other, sku, price);
        mvc.perform(get("/api/v1/seller/listings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/catalog/skus/{sku}/suppliers", sku).with(applicant))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/admin/sellers/{seller}/listings/{id}/approve?version=0", other, listing.id())
                        .with(applicant)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/seller/listings").with(applicant).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"skuId":"%s","terms":{"sellerSkuCode":"A","proposedSupplyPrice":50,
                                "minimumOrderQuantity":10,"leadTimeDays":2}}
                                """.formatted(sku)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DRAFT"));
        mvc.perform(get("/api/v1/seller/listings/{id}", listing.id()).with(applicant))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateListingsAreRejectedPerSeller() {
        listings.create(token(), request(sku));
        assertThatThrownBy(() -> listings.createForSeller(sellerId, admin, request(sku)))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.LISTING_EXISTS));
    }

    @Test
    void discontinuedSkuCannotBePurchased() {
        var listing = offer(sellerId, sku, price);
        when(catalog.findSkusByIds(Set.of(sku))).thenReturn(Map.of(sku, snapshot(sku, SkuStatus.DISCONTINUED)));
        assertThatThrownBy(() -> procurement.preparePurchase(new PreparePurchaseCommand(sellerId, List.of(line(listing, 10)))))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.LISTING_INACTIVE_SKU));
    }

    @Test
    void duplicateLinesCannotBypassPackMinimums() {
        var line = line(offer(sellerId, sku, price), 5);
        assertThatThrownBy(() -> procurement.preparePurchase(new PreparePurchaseCommand(sellerId, List.of(line, line))))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.PURCHASE_INVALID));
    }

    @Test
    void foreignSellerLineFailsTheWholeOrder() {
        var listing = offer(supplier(UUID.randomUUID()), sku, price);
        assertThatThrownBy(() -> procurement.preparePurchase(new PreparePurchaseCommand(sellerId, List.of(line(listing, 10)))))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.LISTING_NOT_FOUND));
    }

    private ListingResponse offer(UUID id, UUID skuId, BigDecimal amount) {
        var created = listings.createForSeller(id, admin, request(skuId));
        return listings.approve(id, admin, created.id(), created.version(), amount);
    }

    private CreateListingRequest request(UUID skuId) {
        return new CreateListingRequest(skuId, new ListingTerms("PACK-" + skuId, price, 10, 2));
    }

    private PreparePurchaseCommand.Line line(ListingResponse listing, int quantity) {
        return PreparePurchaseCommand.Line.builder().listingId(listing.id()).skuId(listing.skuId())
                .listingVersion(listing.version()).orderedQuantity(quantity)
                .expectedUnitPrice(listing.approvedSupplyPrice()).build();
    }

    private SkuSnapshot snapshot(UUID id, SkuStatus status) {
        return SkuSnapshot.builder().id(id).skuCode("SKU-" + id).name("Test pack").status(status)
                .packQuantity(BigDecimal.ONE).unitOfMeasure(UnitOfMeasure.KG).storageType(StorageType.DRY).build();
    }

    private Jwt token() {
        return Jwt.withTokenValue("test").header("alg", "none").claim("sub", owner.toString())
                .claim("roles", List.of("SELLER")).build();
    }

    private UUID supplier(UUID account) {
        var seller = new Seller(account, SellerBusinessDetails.builder().legalName("Supplier").displayName("Supplier")
                .sellerType(SellerType.DISTRIBUTOR).build(), now);
        seller.classify(admin, false, false, now);
        seller.submit(now);
        seller.approve(admin, now);
        UUID id = sellers.saveAndFlush(seller).getId();
        var registered = SellerAddressDetails.builder().addressType(SellerAddressType.REGISTERED)
                .addressLine1("Test Street").city("Mumbai").state("Maharashtra").postalCode("400001").build();
        addresses.save(new SellerAddress(id, registered, true, now));
        verified(id, SellerDocumentType.PAN_CARD, "ABCDE1234F");
        verified(id, SellerDocumentType.ADDRESS_PROOF, null);
        var cheque = verified(id, SellerDocumentType.CANCELLED_CHEQUE, null);
        var details = new BankAccountDetails("Supplier", "001234567890", BankAccountType.CURRENT, "HDFC0001234");
        var bank = new SellerBankAccount(id, details, cipher.encrypt(id, details.accountNumber()), now);
        bank.verify(admin, cheque, now);
        accounts.save(bank);
        var today = SellerAgreement.businessDate(now);
        var terms = AgreementTerms.builder().paymentCycleDays(15).paymentDueBasis(PaymentDueBasis.GOODS_ACCEPTANCE)
                .ownershipTransferPoint(OwnershipTransferPoint.GOODS_ACCEPTANCE)
                .effectiveFrom(today).effectiveUntil(today.plusDays(30)).build();
        var agreement = new SellerAgreement(id, admin, terms, now);
        agreement.attach(UUID.randomUUID(), now);
        agreement.send(now);
        agreement.accept(account, now);
        agreements.saveAndFlush(agreement);
        return id;
    }

    private UUID verified(UUID id, SellerDocumentType type, String number) {
        var document = new SellerDocument(id, type, new SellerDocumentUpload(type.name(), number, null),
                UUID.randomUUID(), "a".repeat(64), now);
        document.activate(now);
        document.verify(admin, now);
        return documents.saveAndFlush(document).getId();
    }
}
