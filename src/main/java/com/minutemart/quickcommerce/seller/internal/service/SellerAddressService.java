package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressBook;
import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressResponse;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateSellerAddressRequest;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAddress;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAddressRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SellerAddressService {
    private final SellerRepository sellers;
    private final SellerAddressRepository addresses;

    public SellerAddressBook list(UUID owner) {
        return SellerAddressBook.from(addresses.findAllBySellerIdOrderByAddressTypeAscCreatedAtAscIdAsc(sellerId(owner)));
    }

    public SellerAddressResponse get(UUID owner, UUID addressId) {
        return SellerAddressResponse.from(address(sellerId(owner), addressId));
    }

    // Submission must call this in the same seller transaction as the status change.
    @Transactional
    public void requireRegisteredAddressForSubmission(UUID owner) {
        UUID sellerId = lockDraft(owner);
        if (addresses.findBySellerIdAndAddressTypeAndDefaultAddressTrue(sellerId, SellerAddressType.REGISTERED)
                .isEmpty()) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_REGISTERED_ADDRESS_REQUIRED);
        }
    }

    @Transactional
    public SellerAddressResponse create(UUID owner, SellerAddressDetails details) {
        UUID sellerId = lockDraft(owner);
        boolean first = addresses.findBySellerIdAndAddressTypeAndDefaultAddressTrue(
                sellerId, details.addressType()).isEmpty();
        var created = new SellerAddress(sellerId, details, first, Instant.now());
        return SellerAddressResponse.from(addresses.saveAndFlush(created));
    }

    @Transactional
    public SellerAddressResponse update(UUID owner, UUID addressId, UpdateSellerAddressRequest request) {
        SellerAddress target = address(lockDraft(owner), addressId);
        target.revise(request.address(), request.version(), Instant.now());
        addresses.flush();
        return SellerAddressResponse.from(target);
    }

    @Transactional
    public SellerAddressResponse setDefault(UUID owner, UUID addressId) {
        UUID sellerId = lockDraft(owner);
        SellerAddress target = address(sellerId, addressId);
        if (!target.isDefaultAddress()) {
            Instant now = Instant.now();
            addresses.findBySellerIdAndAddressTypeAndDefaultAddressTrue(sellerId, target.getAddressType())
                    .ifPresent(previous -> previous.clearDefault(now));
            // Release the unique default slot before assigning it to another row.
            addresses.flush();
            target.markDefault(now);
            addresses.flush();
        }
        return SellerAddressResponse.from(target);
    }

    @Transactional
    public void delete(UUID owner, UUID addressId) {
        UUID sellerId = lockDraft(owner);
        SellerAddress target = address(sellerId, addressId);
        addresses.delete(target);
        if (target.isDefaultAddress() && target.getAddressType().allowsMultiple()) {
            addresses.flush();
            addresses.findFirstBySellerIdAndAddressTypeOrderByCreatedAtAscIdAsc(sellerId, target.getAddressType())
                    .ifPresent(next -> next.markDefault(Instant.now()));
        }
    }

    private UUID sellerId(UUID owner) {
        return sellers.findByOwnerAccountId(owner).orElseThrow(SellerAddressService::sellerNotFound).getId();
    }

    // All address writes lock the same seller, even when no address of this type exists yet.
    private UUID lockDraft(UUID owner) {
        Seller seller = sellers.findByOwnerForUpdate(owner).orElseThrow(SellerAddressService::sellerNotFound);
        seller.requireDraft();
        return seller.getId();
    }

    private SellerAddress address(UUID sellerId, UUID addressId) {
        return addresses.findByIdAndSellerId(addressId, sellerId)
                .orElseThrow(() -> new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_ADDRESS_NOT_FOUND));
    }

    private static SellerException sellerNotFound() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND);
    }
}
