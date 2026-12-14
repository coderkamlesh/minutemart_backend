package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectSellerDocumentRequest(@NotBlank @Size(max = 500) String reason) {}
