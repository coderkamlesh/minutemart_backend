package com.minutemart.quickcommerce.seller.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum SellerErrorCode implements ErrorCode {
    SELLER_NOT_FOUND("Seller registration not found."),
    SELLER_NOT_EDITABLE("Only a draft registration can be edited."),
    SELLER_VERSION_CONFLICT("Registration has changed. Reload before saving."),
    SELLER_TRANSITION_INVALID("This action is not available in the current seller status."),
    SELLER_SELF_REVIEW("You cannot review your own seller registration."),
    SELLER_REASON_REQUIRED("Provide a nonblank decision reason of up to 500 characters."),
    SELLER_SUBMISSION_INCOMPLETE("Complete the submission requirements in the seller checklist."),
    SELLER_CLASSIFICATION_REQUIRED("An administrator must classify the supplier before approval."),
    SELLER_TRADING_DISABLED("Trading requires an approved seller with current verification."),
    SELLER_PAGE_INVALID("Page must be nonnegative and size must be between 1 and 100."),
    SELLER_REGISTERED_ADDRESS_REQUIRED("A registered address is required to submit the application."),
    SELLER_ADDRESS_NOT_FOUND("Seller address not found."),
    SELLER_ADDRESS_ALREADY_EXISTS("An address of this type already exists."),
    SELLER_ADDRESS_TYPE_IMMUTABLE("Address type cannot be changed."),
    SELLER_ADDRESS_VERSION_CONFLICT("Address has changed. Reload before saving."),
    SELLER_DOCUMENT_NOT_FOUND("Seller document not found."),
    SELLER_DOCUMENT_INVALID("Provide a valid JPEG, PNG or unencrypted PDF of up to 20 pages."),
    SELLER_DOCUMENT_TOO_LARGE("Document exceeds the 5 MiB limit."),
    SELLER_DOCUMENT_METADATA_INVALID("Document number or expiry is invalid for this document type."),
    SELLER_DOCUMENT_CONFLICT("The document changed or an upload is pending. Reload and retry."),
    SELLER_DOCUMENT_EXPIRED("An expired document cannot be verified."),
    SELLER_DOCUMENT_SELF_REVIEW("You cannot review your own documents."),
    SELLER_DOCUMENTS_REQUIRED("Required KYC documents are missing, expired or not verified."),
    SELLER_BANK_ACCOUNT_NOT_FOUND("Seller bank account not found."),
    SELLER_BANK_ACCOUNT_EXISTS("A bank account already exists for this seller."),
    SELLER_BANK_ACCOUNT_CONFLICT("Bank details or review status changed. Reload before continuing."),
    SELLER_BANK_ACCOUNT_MISMATCH("The supplied account number does not match."),
    SELLER_BANK_CHEQUE_REQUIRED("A current verified cancelled cheque is required."),
    SELLER_BANK_SELF_REVIEW("You cannot review your own bank account."),
    SELLER_BANK_VERIFICATION_REQUIRED("A verified bank account is required for seller approval."),
    AGREEMENT_NOT_FOUND("Agreement or agreement document not found."),
    AGREEMENT_CONFLICT("Agreement status, upload or version has changed. Reload and retry."),
    AGREEMENT_INVALID("Check the agreement terms, dates and decision reason."),
    AGREEMENT_PDF_REQUIRED("Upload a valid private PDF before sending the agreement."),
    AGREEMENT_SELF_REVIEW("Owners cannot administer their own agreements."),
    AGREEMENT_OVERLAP("The agreement overlaps an accepted agreement."),
    AGREEMENT_REQUIRED("An active procurement agreement is required."),
    LISTING_NOT_FOUND("Seller listing not found."),
    LISTING_EXISTS("This seller already has a listing for the SKU."),
    LISTING_INACTIVE_SKU("An active catalog SKU is required."),
    LISTING_INVALID("Check the supplier SKU code, INR price, pack quantity, lead time or reason."),
    LISTING_CONFLICT("The listing has changed or the requested action is unavailable."),
    PURCHASE_INVALID("Provide distinct listing lines with quantities, versions and expected INR prices."),
    PURCHASE_BELOW_MINIMUM("An ordered pack quantity is below the listing minimum."),
    PURCHASE_PRICE_CHANGED("The approved supply price has changed. Refresh the offer."),
    SELLER_TAX_ID_MISMATCH("GSTIN does not match the supplied PAN.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
