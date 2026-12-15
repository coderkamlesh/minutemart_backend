package com.minutemart.quickcommerce.warehouse.internal.web;

import static com.minutemart.quickcommerce.warehouse.internal.web.ReceivingWeb.actor;
import static com.minutemart.quickcommerce.warehouse.internal.web.ReceivingWeb.ok;

import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.InspectionDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.InspectionSummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.SubmitInspectionsRequest;
import com.minutemart.quickcommerce.warehouse.internal.service.QualityInspectionQuery;
import com.minutemart.quickcommerce.warehouse.internal.service.QualityInspectionService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/warehouses/{warehouseId}")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class QualityInspectionController {
    private final QualityInspectionService inspections;
    private final QualityInspectionQuery query;

    @GetMapping("/quality-inspections/pending")
    ResponseEntity<ApiResponse<GoodsReceiptPage>> pending(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(query.pending(warehouseId, actor(jwt), page, size), "Pending inspections retrieved.");
    }

    @GetMapping("/goods-receipts/{id}/inspection-summary")
    ResponseEntity<ApiResponse<InspectionSummary>> summary(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.summary(warehouseId, id, actor(jwt)), "Inspection summary retrieved.");
    }

    @PostMapping("/goods-receipts/{id}/inspections")
    ResponseEntity<ApiResponse<List<InspectionDetails>>> submit(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SubmitInspectionsRequest request) {
        var result = inspections.submit(warehouseId, id, actor(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Quality inspections recorded."));
    }

    @GetMapping("/goods-receipts/{id}/inspections")
    ResponseEntity<ApiResponse<List<InspectionDetails>>> history(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.history(warehouseId, id, actor(jwt)), "Inspection history retrieved.");
    }

    @GetMapping("/quality-inspections/{id}")
    ResponseEntity<ApiResponse<InspectionDetails>> details(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.details(warehouseId, id, actor(jwt)), "Quality inspection retrieved.");
    }
}
