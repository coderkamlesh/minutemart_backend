package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.api.PreparePurchaseCommand;
import com.minutemart.quickcommerce.seller.api.ProcurementSnapshot;
import com.minutemart.quickcommerce.seller.api.SellerProcurementApi;
import com.minutemart.quickcommerce.seller.api.SellerTradingApi;
import com.minutemart.quickcommerce.seller.internal.dto.AgreementResponse;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAddressRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerProcurementService implements SellerProcurementApi {
    private final SellerTradingApi trading;
    private final SellerRepository sellers;
    private final SellerAddressRepository addresses;
    private final SellerAgreementService agreements;
    private final ProcurementLines lines;

    @Override
    @Transactional
    public ProcurementSnapshot preparePurchase(PreparePurchaseCommand command) {
        UUID sellerId = command.sellerId();
        trading.requireEligible(sellerId);
        var items = lines.prepare(command);
        var subtotal = items.stream().map(ProcurementSnapshot.Item::lineAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return ProcurementSnapshot.builder()
                .supplier(supplier(sellerId)).agreement(terms(agreements.requireActive(sellerId)))
                .items(items).currency("INR").subtotal(subtotal).preparedAt(Instant.now()).build();
    }

    private ProcurementSnapshot.Supplier supplier(UUID sellerId) {
        var seller = sellers.findById(sellerId).orElseThrow(() ->
                new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND));
        var address = addresses.findBySellerIdAndAddressTypeAndDefaultAddressTrue(sellerId, SellerAddressType.REGISTERED)
                .orElseThrow(() -> new SellerException(
                        HttpStatus.CONFLICT, SellerErrorCode.SELLER_REGISTERED_ADDRESS_REQUIRED));
        var registered = ProcurementSnapshot.Address.builder()
                .addressLine1(address.getAddressLine1()).addressLine2(address.getAddressLine2())
                .city(address.getCity()).state(address.getState())
                .postalCode(address.getPostalCode()).countryCode(address.getCountryCode()).build();
        return ProcurementSnapshot.Supplier.builder()
                .sellerId(sellerId).sellerCode(seller.getSellerCode()).legalName(seller.getLegalName())
                .gstNumber(seller.getGstNumber()).registeredAddress(registered).build();
    }

    private static ProcurementSnapshot.Agreement terms(AgreementResponse agreement) {
        return ProcurementSnapshot.Agreement.builder()
                .agreementId(agreement.id()).agreementNumber(agreement.agreementNumber()).version(agreement.version())
                .paymentCycleDays(agreement.paymentCycleDays()).paymentDueBasis(agreement.paymentDueBasis().name())
                .ownershipTransferPoint(agreement.ownershipTransferPoint().name())
                .effectiveFrom(agreement.effectiveFrom()).effectiveUntil(agreement.effectiveUntil()).build();
    }
}
