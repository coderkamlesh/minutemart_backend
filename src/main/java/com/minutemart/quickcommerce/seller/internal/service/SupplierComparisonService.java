package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.ListingPage;
import com.minutemart.quickcommerce.seller.internal.dto.SupplierOffer;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAddress;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.entity.SellerBankAccount;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.entity.SellerListing;
import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAddressRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAgreementRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerBankAccountRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerListingRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SupplierComparisonService {
    private final ListingAccess access;
    private final SellerListingRepository listings;
    private final SellerRepository sellers;
    private final SellerAddressRepository addresses;
    private final SellerDocumentRepository documents;
    private final SellerBankAccountRepository accounts;
    private final SellerAgreementRepository agreements;

    public ListingPage<SupplierOffer> compare(UUID skuId, int page, int size) {
        access.requireActiveSku(skuId);
        var result = listings.offers(skuId, ListingStatus.ACTIVE, SellerStatus.APPROVED,
                SellerListingQuery.page(page, size));
        var offers = result.getContent().isEmpty() ? List.<SupplierOffer>of() : enrich(result.getContent());
        return new ListingPage<>(offers, page, size, result.getTotalElements());
    }

    // Read all eligibility evidence for the page in batches; purchase preparation rechecks it under lock.
    private List<SupplierOffer> enrich(List<SellerListing> rows) {
        var now = Instant.now();
        var ids = rows.stream().map(SellerListing::getSellerId).collect(Collectors.toSet());
        var suppliers = sellers.findAllById(ids).stream().collect(Collectors.toMap(Seller::getId, Function.identity()));
        var registered = addresses.findBySellerIdInAndAddressTypeAndDefaultAddressTrue(ids, SellerAddressType.REGISTERED)
                .stream().map(SellerAddress::getSellerId).collect(Collectors.toSet());
        var banks = accounts.findBySellerIdIn(ids).stream()
                .collect(Collectors.toMap(SellerBankAccount::getSellerId, Function.identity()));
        var current = agreements.withCurrentAgreement(ids, AgreementStatus.ACCEPTED, SellerAgreement.businessDate(now));
        var evidence = documents.findBySellerIdInAndStateIn(ids, Set.of(DocumentState.ACTIVE, DocumentState.STAGED))
                .stream().collect(Collectors.groupingBy(SellerDocument::getSellerId));
        return rows.stream().map(row -> {
            var id = row.getSellerId();
            var seller = suppliers.get(id);
            var docs = evidence.getOrDefault(id, List.of());
            var active = docs.stream().filter(d -> d.getState() == DocumentState.ACTIVE).toList();
            var checklist = SellerChecklistPolicy.evaluate(seller, now, registered.contains(id),
                    Optional.ofNullable(banks.get(id)), active, active.size() != docs.size(), current.contains(id));
            return SupplierOffer.builder()
                    .sellerId(id).sellerCode(seller.getSellerCode()).legalName(seller.getLegalName())
                    .listingId(row.getId()).listingVersion(row.getVersion()).skuId(row.getSkuId())
                    .sellerSkuCode(row.getSellerSkuCode()).approvedSupplyPrice(row.getApprovedSupplyPrice())
                    .currency(row.getCurrency()).minimumOrderQuantity(row.getMinimumOrderQuantity())
                    .leadTimeDays(row.getLeadTimeDays()).tradingEligible(checklist.tradingEligible()).build();
        }).toList();
    }
}
