package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.ListingPage;
import com.minutemart.quickcommerce.seller.internal.dto.SupplierOffer;
import com.minutemart.quickcommerce.seller.internal.service.SupplierComparisonService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SupplierComparisonController {
    private final SupplierComparisonService comparisons;

    @GetMapping("/api/v1/admin/catalog/skus/{skuId}/suppliers")
    ResponseEntity<ApiResponse<ListingPage<SupplierOffer>>> suppliers(@PathVariable UUID skuId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return SellerDocumentResponses.ok(comparisons.compare(skuId, page, size), "Supplier offers retrieved.");
    }
}
