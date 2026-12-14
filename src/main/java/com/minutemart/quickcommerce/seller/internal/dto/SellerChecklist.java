package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SellerChecklist(
        UUID sellerId,
        SellerStatus status,
        long version,
        boolean classified,
        Boolean foodSupplier,
        Boolean businessRegistrationRequired,
        boolean registeredAddress,
        Set<SellerDocumentType> missingOrInvalidDocuments,
        Set<SellerDocumentType> pendingDocuments,
        boolean uploadPending,
        boolean bankSubmitted,
        boolean bankVerified,
        boolean activeAgreement,
        boolean canSubmit,
        boolean canApprove,
        boolean canReactivate,
        boolean tradingEligible) {}
