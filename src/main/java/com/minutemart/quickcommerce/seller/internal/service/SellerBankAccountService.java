package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.BankAccountDetails;
import com.minutemart.quickcommerce.seller.internal.dto.RejectBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBankAccountResponse;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.dto.VerifyBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerBankAccount;
import com.minutemart.quickcommerce.seller.internal.enums.BankVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerBankAccountRepository;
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
public class SellerBankAccountService {
    private final SellerRepository sellers;
    private final SellerBankAccountRepository accounts;
    private final BankAccountCipher cipher;
    private final BankChequePolicy cheques;

    @Transactional
    public SellerBankAccountResponse create(UUID owner, BankAccountDetails details) {
        UUID sellerId = lockDraft(owner);
        if (accounts.findBySellerId(sellerId).isPresent()) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_BANK_ACCOUNT_EXISTS);
        }
        var account = new SellerBankAccount(sellerId, details, cipher.encrypt(sellerId, details.accountNumber()),
                Instant.now());
        return SellerBankAccountResponse.from(accounts.saveAndFlush(account));
    }

    public SellerBankAccountResponse current(UUID owner) {
        var seller = sellers.findByOwnerAccountId(owner).orElseThrow(SellerBankAccountService::missingSeller);
        return forSeller(seller.getId());
    }

    public SellerBankAccountResponse forSeller(UUID sellerId) {
        return SellerBankAccountResponse.from(account(sellerId));
    }

    @Transactional
    public SellerBankAccountResponse update(UUID owner, UpdateBankAccountRequest request) {
        UUID sellerId = lockDraft(owner);
        var account = account(sellerId);
        account.requireCurrent(request.bankAccountId(), request.version());
        var details = request.details();
        account.replace(details, cipher.encrypt(sellerId, details.accountNumber()), Instant.now());
        return flush(account);
    }

    @Transactional
    public void delete(UUID owner, UUID bankAccountId, long version) {
        var account = account(lockDraft(owner));
        account.requireCurrent(bankAccountId, version);
        accounts.delete(account);
    }

    @Transactional
    public SellerBankAccountResponse verify(UUID sellerId, UUID reviewer, VerifyBankAccountRequest request) {
        var account = lockReview(sellerId, reviewer, request.bankAccountId(), request.version());
        Instant now = Instant.now();
        cheques.requireVerified(sellerId, request.documentId(), now);
        if (!cipher.matches(sellerId, account.getAccountNumberEncrypted(), request.accountNumber())) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_BANK_ACCOUNT_MISMATCH);
        }
        account.verify(reviewer, request.documentId(), now);
        return flush(account);
    }

    @Transactional
    public SellerBankAccountResponse reject(UUID sellerId, UUID reviewer, RejectBankAccountRequest request) {
        var account = lockReview(sellerId, reviewer, request.bankAccountId(), request.version());
        account.reject(reviewer, request.reason(), Instant.now());
        return flush(account);
    }

    // Call in the same transaction as the seller approval transition.
    @Transactional
    public void requireVerifiedForApproval(UUID sellerId) {
        sellers.findByIdForUpdate(sellerId).orElseThrow(SellerBankAccountService::missingSeller);
        var account = accounts.findBySellerId(sellerId)
                .filter(bank -> bank.getVerificationStatus() == BankVerificationStatus.VERIFIED)
                .orElseThrow(() -> new SellerException(
                        HttpStatus.CONFLICT, SellerErrorCode.SELLER_BANK_VERIFICATION_REQUIRED));
        cheques.requireVerified(sellerId, account.getVerifiedDocumentId(), Instant.now());
    }

    private SellerBankAccount lockReview(UUID sellerId, UUID reviewer, UUID bankAccountId, long version) {
        Seller seller = sellers.findByIdForUpdate(sellerId).orElseThrow(SellerBankAccountService::missingSeller);
        if (seller.getOwnerAccountId().equals(reviewer)) {
            throw new SellerException(HttpStatus.FORBIDDEN, SellerErrorCode.SELLER_BANK_SELF_REVIEW);
        }
        var account = account(sellerId);
        account.requireCurrent(bankAccountId, version);
        if ((seller.getStatus() != SellerStatus.DRAFT && seller.getStatus() != SellerStatus.PENDING_VERIFICATION)
                || account.getVerificationStatus() != BankVerificationStatus.PENDING) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_BANK_ACCOUNT_CONFLICT);
        }
        return account;
    }

    private UUID lockDraft(UUID owner) {
        var seller = sellers.findByOwnerForUpdate(owner).orElseThrow(SellerBankAccountService::missingSeller);
        seller.requireDraft();
        return seller.getId();
    }

    private SellerBankAccount account(UUID sellerId) {
        return accounts.findBySellerId(sellerId).orElseThrow(() ->
                new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_BANK_ACCOUNT_NOT_FOUND));
    }

    private SellerBankAccountResponse flush(SellerBankAccount account) {
        accounts.flush();
        return SellerBankAccountResponse.from(account);
    }

    private static SellerException missingSeller() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND);
    }
}
